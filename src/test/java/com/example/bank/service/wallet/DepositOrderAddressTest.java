package com.example.bank.service.wallet;

import com.example.bank.dto.request.wallet.user.CreateDepositOrderRequest;
import com.example.bank.entity.wallet.DepositAddress;
import com.example.bank.entity.wallet.DepositOrder;
import com.example.bank.entity.wallet.WalletSettings;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.wallet.DepositAddressRepository;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositOrderAddressTest {
    @Mock WalletSettingsRepository walletSettingsRepository;
    @Mock DepositAddressRepository depositAddressRepository;
    @Mock DepositOrderRepository depositOrderRepository;
    @Mock StringRedisTemplate stringRedisTemplate;
    @Mock ValueOperations<String, String> values;
    @Mock ApplicationEventPublisher applicationEventPublisher;
    @InjectMocks DepositServiceImpl service;

    @Test void orderNeedsNoUserAddressAndKeepsOursAsDestination() {
        WalletSettings settings = mock(WalletSettings.class);
        when(settings.getMinDepositAmount()).thenReturn(BigDecimal.ONE);
        when(settings.getDepositFeePercent()).thenReturn(BigDecimal.ZERO);
        DepositAddress ours = mock(DepositAddress.class);
        when(ours.getAddress()).thenReturn("our-wallet");
        when(stringRedisTemplate.opsForValue()).thenReturn(values);
        when(walletSettingsRepository.findByIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.of(settings));
        when(depositAddressRepository.findFirstByCurrencyAndNetworkAndStatus(Stablecoin.USDT, "TRC20", "ACTIVE"))
                .thenReturn(Optional.of(ours));
        CreateDepositOrderRequest request = new CreateDepositOrderRequest();
        request.setAmount(new BigDecimal("100"));

        request.setCurrency(Stablecoin.USDT);
        request.setNetwork(CryptoNetwork.TRC20);

        service.createDepositOrder(request, 1L);

        ArgumentCaptor<DepositOrder> saved = ArgumentCaptor.forClass(DepositOrder.class);
        verify(depositOrderRepository).save(saved.capture());
        assertEquals("our-wallet", saved.getValue().getDestinationAddress());
        assertNull(saved.getValue().getSourceAddress());
    }
}
