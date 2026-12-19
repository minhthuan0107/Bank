package com.example.bank.service.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.user.CreateDepositOrderRequest;
import com.example.bank.dto.request.wallet.user.DepositPreviewRequest;
import com.example.bank.entity.wallet.UserDepositAddress;
import com.example.bank.entity.wallet.DepositOrder;
import com.example.bank.entity.wallet.WalletSettings;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.wallet.UserDepositAddressRepository;
import com.example.bank.repository.wallet.DepositOrderRepository;
import com.example.bank.repository.wallet.WalletSettingsRepository;
import com.example.bank.service.wallet.user.impl.DepositServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositOrderAddressTest {
    @Mock WalletSettingsRepository walletSettingsRepository;
    @Mock UserDepositAddressRepository userDepositAddressRepository;
    @Mock DepositOrderRepository depositOrderRepository;
    @Mock StringRedisTemplate stringRedisTemplate;
    @Mock ValueOperations<String, String> values;
    @Mock ApplicationEventPublisher applicationEventPublisher;
    @InjectMocks DepositServiceImpl service;

    private UserDepositAddress address(Stablecoin currency, CryptoNetwork network, String value) {
        UserDepositAddress row = new UserDepositAddress();
        row.setUserId(1L);
        row.setCurrency(currency);
        row.setNetwork(network);
        row.setAddress(value);
        return row;
    }

    private void settingsAndLimit() {
        WalletSettings settings = mock(WalletSettings.class);
        when(settings.getMinDepositAmount()).thenReturn(BigDecimal.ONE);
        lenient().when(settings.getDepositFeePercent()).thenReturn(BigDecimal.ZERO);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(values);
        when(walletSettingsRepository.findByIdAndStatus(1L, "ACTIVE")).thenReturn(java.util.Optional.of(settings));
    }

    private CreateDepositOrderRequest order(Stablecoin currency, CryptoNetwork network) {
        CreateDepositOrderRequest request = new CreateDepositOrderRequest();
        request.setAmount(new BigDecimal("100"));
        request.setCurrency(currency);
        request.setNetwork(network);
        return request;
    }

    @Test void singleAddressIsUsedByDefault() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L))
                .thenReturn(List.of(address(Stablecoin.USDC, CryptoNetwork.BEP20, "our-wallet")));

        service.createDepositOrder(order(null, null), 1L);

        ArgumentCaptor<DepositOrder> saved = ArgumentCaptor.forClass(DepositOrder.class);
        verify(depositOrderRepository).save(saved.capture());
        assertEquals("our-wallet", saved.getValue().getDestinationAddress());
        assertEquals(Stablecoin.USDC, saved.getValue().getCurrency());
        assertEquals("BEP20", saved.getValue().getNetwork());
        assertNull(saved.getValue().getSourceAddress());
    }

    @Test void withTwoAddressesTheChosenNetworkIsUsed() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-wallet"),
                address(Stablecoin.USDT, CryptoNetwork.BEP20, "bsc-wallet")));

        service.createDepositOrder(order(Stablecoin.USDT, CryptoNetwork.BEP20), 1L);

        ArgumentCaptor<DepositOrder> saved = ArgumentCaptor.forClass(DepositOrder.class);
        verify(depositOrderRepository).save(saved.capture());
        assertEquals("bsc-wallet", saved.getValue().getDestinationAddress());
        assertEquals("BEP20", saved.getValue().getNetwork());
    }

    @Test void networkAloneIsEnoughWhenItPicksOneAddress() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-wallet"),
                address(Stablecoin.USDC, CryptoNetwork.BASE, "base-wallet")));

        service.createDepositOrder(order(null, CryptoNetwork.BASE), 1L);

        ArgumentCaptor<DepositOrder> saved = ArgumentCaptor.forClass(DepositOrder.class);
        verify(depositOrderRepository).save(saved.capture());
        assertEquals("base-wallet", saved.getValue().getDestinationAddress());
    }

    @Test void withTwoAddressesAChoiceIsRequired() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-wallet"),
                address(Stablecoin.USDT, CryptoNetwork.BEP20, "bsc-wallet")));

        WalletException error = assertThrows(WalletException.class,
                () -> service.createDepositOrder(order(null, null), 1L));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_SELECTION_REQUIRED, error.getMessage());
        verify(depositOrderRepository, never()).save(any());
    }

    @Test void aNetworkThatIsAmbiguousNeedsTheCurrencyToo() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.BEP20, "usdt-wallet"),
                address(Stablecoin.USDC, CryptoNetwork.BEP20, "usdc-wallet")));

        WalletException error = assertThrows(WalletException.class,
                () -> service.createDepositOrder(order(null, CryptoNetwork.BEP20), 1L));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_SELECTION_REQUIRED, error.getMessage());
    }

    @Test void anAddressTheUserDoesNotHaveIsRefused() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-wallet")));

        WalletException error = assertThrows(WalletException.class,
                () -> service.createDepositOrder(order(Stablecoin.USDC, CryptoNetwork.BASE), 1L));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_SELECTION_INVALID, error.getMessage());
        verify(depositOrderRepository, never()).save(any());
    }

    @Test void previewShowsTheChosenAddress() {
        WalletSettings settings = mock(WalletSettings.class);
        when(settings.getMinDepositAmount()).thenReturn(BigDecimal.ONE);
        when(settings.getDepositFeePercent()).thenReturn(BigDecimal.ZERO);
        when(walletSettingsRepository.findByIdAndStatus(1L, "ACTIVE")).thenReturn(java.util.Optional.of(settings));
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of(
                address(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-wallet"),
                address(Stablecoin.USDT, CryptoNetwork.BEP20, "bsc-wallet")));
        DepositPreviewRequest request = new DepositPreviewRequest();
        request.setAmount(new BigDecimal("100"));
        request.setCurrency(Stablecoin.USDT);
        request.setNetwork(CryptoNetwork.TRC20);

        var preview = service.previewDeposit(request, 1L);

        assertEquals("tron-wallet", preview.getAddress());
        assertEquals("TRC20", preview.getNetwork());
    }

    @Test void depositIsRefusedUntilAnAddressIsEntered() {
        settingsAndLimit();
        when(userDepositAddressRepository.findAllByUserId(1L)).thenReturn(List.of());

        WalletException error = assertThrows(WalletException.class,
                () -> service.createDepositOrder(order(null, null), 1L));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_NOT_ASSIGNED, error.getMessage());
        verify(depositOrderRepository, never()).save(any());
    }
}
