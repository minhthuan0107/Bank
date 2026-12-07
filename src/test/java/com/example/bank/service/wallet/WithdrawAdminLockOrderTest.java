package com.example.bank.service.wallet;

import com.example.bank.common.config.properties.WalletProperties;
import com.example.bank.dto.request.wallet.admin.UpdateWithdrawStatusRequest;
import com.example.bank.entity.wallet.Wallet;
import com.example.bank.entity.wallet.WithdrawOrder;
import com.example.bank.enums.wallet.WithdrawOrderStatus;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.WalletRepository;
import com.example.bank.repository.wallet.WithdrawOrderRepository;
import com.example.bank.service.wallet.admin.impl.WithdrawAdminServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WithdrawAdminLockOrderTest {
    @Mock WithdrawOrderRepository orders;
    @Mock WalletRepository wallets;
    @Mock UserRepository users;
    @Mock WalletProperties walletProperties;
    @InjectMocks WithdrawAdminServiceImpl service;

    private Wallet wallet;
    private WithdrawOrder order;

    private void pendingOrder() {
        wallet = new Wallet();
        wallet.setAvailableBalance(new BigDecimal("10"));
        wallet.setTotalBalance(new BigDecimal("10"));
        order = mock(WithdrawOrder.class);
        when(order.getStatus()).thenReturn(WithdrawOrderStatus.PENDING_ADMIN);
        lenient().when(order.getAmount()).thenReturn(new BigDecimal("40"));
        when(orders.findUserIdByOrderNo("WD1")).thenReturn(Optional.of(7L));
        when(wallets.findByUserIdForUpdate(7L)).thenReturn(Optional.of(wallet));
        when(orders.findByOrderNoForUpdate("WD1")).thenReturn(Optional.of(order));
    }

    private UpdateWithdrawStatusRequest request(WithdrawOrderStatus status) {
        UpdateWithdrawStatusRequest request = new UpdateWithdrawStatusRequest();
        request.setStatus(status);
        return request;
    }

    @Test void walletIsLockedBeforeTheOrder() {
        pendingOrder();

        service.updateWithdrawStatus("WD1", request(WithdrawOrderStatus.SUCCESS));

        InOrder inOrder = inOrder(wallets, orders);
        inOrder.verify(wallets).findByUserIdForUpdate(7L);
        inOrder.verify(orders).findByOrderNoForUpdate("WD1");
        verify(order).markSuccess();
        assertEquals(0, wallet.getAvailableBalance().compareTo(new BigDecimal("10")));
    }

    @Test void rejectionReturnsTheAmount() {
        pendingOrder();

        service.updateWithdrawStatus("WD1", request(WithdrawOrderStatus.FAILED));

        verify(order).markFailed();
        assertEquals(0, wallet.getAvailableBalance().compareTo(new BigDecimal("50")));
        assertEquals(0, wallet.getTotalBalance().compareTo(new BigDecimal("50")));
    }
}
