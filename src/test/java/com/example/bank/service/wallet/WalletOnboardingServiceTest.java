package com.example.bank.service.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.entity.wallet.WalletExternalAddress;
import com.example.bank.enums.wallet.DepositOrderStatus;
import com.example.bank.repository.wallet.DepositOrderRepository;
import com.example.bank.repository.wallet.WalletExternalAddressRepository;
import com.example.bank.service.wallet.user.impl.WalletOnboardingServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletOnboardingServiceTest {
    @Mock WalletExternalAddressRepository addresses;
    @Mock DepositOrderRepository deposits;
    @InjectMocks WalletOnboardingServiceImpl service;

    private void given(boolean address, boolean approved, boolean pending) {
        lenient().when(addresses.findByUserId(1L)).thenReturn(
                address ? Optional.of(mock(WalletExternalAddress.class)) : Optional.empty());
        lenient().when(deposits.existsByUserIdAndStatus(1L, DepositOrderStatus.SUCCESS)).thenReturn(approved);
        lenient().when(deposits.existsByUserIdAndStatus(1L, DepositOrderStatus.PENDING)).thenReturn(pending);
    }

    private String refusal() {
        return assertThrows(WalletException.class, () -> service.requireCardEligibility(1L)).getMessage();
    }

    @Test void approvedDepositAllowsACardWithoutAnAddress() {
        given(false, true, false);
        service.requireCardEligibility(1L);
        var status = service.getStatus(1L);
        assertFalse(status.addressConfigured());
        assertTrue(status.canApplyCard());
    }

    @Test void pendingDepositIsNotEnough() {
        given(true, false, true);
        assertEquals(MessageKeys.CARD_CREATION_DEPOSIT_REQUIRED, refusal());
        var status = service.getStatus(1L);
        assertTrue(status.depositPending());
        assertFalse(status.canApplyCard());
    }

    @Test void addressAndApprovedDepositAllowACard() {
        given(true, true, false);
        service.requireCardEligibility(1L);
        assertTrue(service.getStatus(1L).canApplyCard());
    }
}
