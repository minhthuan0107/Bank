package com.example.bank.service.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.user.CreateDepositOrderRequest;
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
import java.util.Optional;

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

    @Test void orderUsesTheUsersOwnDepositAddress() {
        WalletSettings settings = mock(WalletSettings.class);
        when(settings.getMinDepositAmount()).thenReturn(BigDecimal.ONE);
        when(settings.getDepositFeePercent()).thenReturn(BigDecimal.ZERO);
        UserDepositAddress ours = new UserDepositAddress();
        ours.setUserId(1L);
        ours.setCurrency(Stablecoin.USDC);
        ours.setNetwork(CryptoNetwork.BEP20);
        ours.setAddress("our-wallet");
        when(stringRedisTemplate.opsForValue()).thenReturn(values);
        when(walletSettingsRepository.findByIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.of(settings));
        when(userDepositAddressRepository.findByUserId(1L)).thenReturn(Optional.of(ours));
        CreateDepositOrderRequest request = new CreateDepositOrderRequest();
        request.setAmount(new BigDecimal("100"));

        service.createDepositOrder(request, 1L);

        ArgumentCaptor<DepositOrder> saved = ArgumentCaptor.forClass(DepositOrder.class);
        verify(depositOrderRepository).save(saved.capture());
        assertEquals("our-wallet", saved.getValue().getDestinationAddress());
        assertEquals(Stablecoin.USDC, saved.getValue().getCurrency());
        assertEquals("BEP20", saved.getValue().getNetwork());
        assertNull(saved.getValue().getSourceAddress());
    }

    @Test void depositIsRefusedUntilAnAddressIsEntered() {
        WalletSettings settings = mock(WalletSettings.class);
        when(settings.getMinDepositAmount()).thenReturn(BigDecimal.ONE);
        when(stringRedisTemplate.opsForValue()).thenReturn(values);
        when(walletSettingsRepository.findByIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.of(settings));
        when(userDepositAddressRepository.findByUserId(1L)).thenReturn(Optional.empty());
        CreateDepositOrderRequest request = new CreateDepositOrderRequest();
        request.setAmount(new BigDecimal("100"));

        WalletException error = assertThrows(WalletException.class, () -> service.createDepositOrder(request, 1L));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_NOT_ASSIGNED, error.getMessage());
        verify(depositOrderRepository, never()).save(any());
    }
}
