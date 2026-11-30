package com.example.bank.service.wallet.infini;

import com.example.bank.entity.wallet.Wallet;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.enums.wallet.CardStatus;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.wallet.WalletRepository;
import com.example.bank.repository.wallet.infini.InfiniBalanceAdjustmentRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniCardTransactionRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.impl.InfiniTransactionLedgerImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InfiniTransactionLedgerTest {
    @Mock InfiniCardRepository cards;
    @Mock InfiniCardTransactionRepository transactions;
    @Mock InfiniFundingOrderRepository fundingOrders;
    @Mock InfiniBalanceAdjustmentRepository adjustments;
    @Mock WalletRepository wallets;
    @InjectMocks InfiniTransactionLedgerImpl ledger;
    Wallet wallet;
    InfiniCard card;
    final Instant readAt = Instant.now();

    @BeforeEach void setup() {
        // total 100 = available 60 + allocated 40 (the card)
        wallet = Wallet.builder().id(5L).userId(1L).currency(Stablecoin.USD)
                .totalBalance(new BigDecimal("100")).availableBalance(new BigDecimal("60"))
                .allocatedBalance(new BigDecimal("40")).frozenBalance(BigDecimal.ZERO).build();
        card = InfiniCard.builder().id(9L).userId(1L).status(CardStatus.ACTIVE)
                .remainingAmount(new BigDecimal("40")).lockedAmount(BigDecimal.ZERO).build();
        lenient().when(cards.findOwnerId(9L)).thenReturn(Optional.of(1L));
        lenient().when(wallets.findByUserIdAndCurrencyForUpdate(1L, Stablecoin.USD)).thenReturn(Optional.of(wallet));
        lenient().when(cards.findByIdForUpdate(9L)).thenReturn(Optional.of(card));
    }

    private void assertWallet(String total, String allocated, String frozen) {
        assertEquals(0, wallet.getTotalBalance().compareTo(new BigDecimal(total)));
        assertEquals(0, wallet.getAllocatedBalance().compareTo(new BigDecimal(allocated)));
        assertEquals(0, wallet.getFrozenBalance().compareTo(new BigDecimal(frozen)));
        assertEquals(0, wallet.getAvailableBalance().compareTo(new BigDecimal("60")));
    }

    @Test void spendingLowersCardAndWalletOnceAndIsAudited() {
        ledger.reconcileBalance(9L, new BigDecimal("32"), readAt);
        ledger.reconcileBalance(9L, new BigDecimal("32"), readAt);
        assertWallet("92", "32", "0");
        assertEquals(0, card.getRemainingAmount().compareTo(new BigDecimal("32")));
        verify(adjustments, times(1)).save(any());
    }

    @Test void refundRaisesTheBalance() {
        ledger.reconcileBalance(9L, new BigDecimal("45"), readAt);
        assertWallet("105", "45", "0");
    }

    @Test void lockedCardAdjustsTheFrozenAmount() {
        card.setStatus(CardStatus.BLOCKED);
        card.setRemainingAmount(BigDecimal.ZERO);
        card.setLockedAmount(new BigDecimal("40"));
        wallet.setAllocatedBalance(BigDecimal.ZERO);
        wallet.setFrozenBalance(new BigDecimal("40"));
        ledger.reconcileBalance(9L, new BigDecimal("30"), readAt);
        assertWallet("90", "0", "30");
        assertEquals(0, card.getLockedAmount().compareTo(new BigDecimal("30")));
    }

    @Test void unresolvedFundingBlocksTheSync() {
        when(fundingOrders.existsByCardIdAndStatusIn(eq(9L), any())).thenReturn(true);
        ledger.reconcileBalance(9L, new BigDecimal("0"), readAt);
        assertWallet("100", "40", "0");
    }

    @Test void fundingChangedDuringTheReadBlocksTheSync() {
        when(fundingOrders.existsByCardIdAndUpdatedAtGreaterThanEqual(9L, readAt)).thenReturn(true);
        ledger.reconcileBalance(9L, new BigDecimal("20"), readAt);
        assertWallet("100", "40", "0");
    }

    @Test void neverMakesTheWalletNegative() {
        wallet.setAllocatedBalance(new BigDecimal("5"));
        ledger.reconcileBalance(9L, new BigDecimal("0"), readAt);
        assertEquals(0, wallet.getAllocatedBalance().compareTo(new BigDecimal("5")));
        verify(adjustments, never()).save(any());
    }

    @Test void emptyListKeepsTheStoredHistory() {
        ledger.replaceTransactions(9L, List.of());
        verify(transactions, never()).deleteByCard(any());
    }
}
