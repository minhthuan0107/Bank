package com.example.bank.service.wallet.infini.impl;

import com.example.bank.entity.wallet.Wallet;
import com.example.bank.entity.wallet.infini.InfiniBalanceAdjustment;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.example.bank.enums.wallet.CardStatus;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.wallet.WalletRepository;
import com.example.bank.repository.wallet.infini.InfiniBalanceAdjustmentRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniCardTransactionRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.InfiniTransactionLedger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static com.example.bank.entity.wallet.infini.InfiniFundingOrder.PENDING;
import static com.example.bank.entity.wallet.infini.InfiniFundingOrder.REVIEW_REQUIRED;

@Service
@RequiredArgsConstructor
@Slf4j
public class InfiniTransactionLedgerImpl implements InfiniTransactionLedger {

    private final InfiniCardRepository cards;
    private final InfiniCardTransactionRepository transactions;
    private final InfiniFundingOrderRepository fundingOrders;
    private final InfiniBalanceAdjustmentRepository adjustments;
    private final WalletRepository wallets;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public InfiniCard startSync(Long cardId) {
        InfiniCard card = cards.findById(cardId).orElseThrow();
        cards.markSynced(cardId, Instant.now());
        return card;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void replaceTransactions(Long cardId, List<InfiniCardTransaction> items) {
        // Serializes concurrent syncs of one card.
        cards.findByIdForUpdate(cardId).orElseThrow();
        if (items.isEmpty()) {
            if (transactions.existsByCardId(cardId)) {
                log.warn("Infini returned no transactions for a card with history cardId={}", cardId);
            }
            return;
        }
        transactions.deleteByCard(cardId);
        transactions.saveAll(items);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reconcileBalance(Long cardId, BigDecimal providerBalance, Instant readStartedAt) {
        if (providerBalance == null || providerBalance.signum() < 0) return;
        Long ownerId = cards.findOwnerId(cardId).orElseThrow();
        // Same lock order as the other card flows: wallet first, then card.
        Wallet wallet = wallets.findByUserIdAndCurrencyForUpdate(ownerId, Stablecoin.USD).orElseThrow();
        InfiniCard card = cards.findByIdForUpdate(cardId).orElseThrow();
        boolean blocked = card.getStatus() == CardStatus.BLOCKED;
        if (!blocked && card.getStatus() != CardStatus.ACTIVE) return;
        // A funding operation changes the provider balance before (or while) it is booked here.
        if (fundingOrders.existsByCardIdAndStatusIn(cardId, List.of(PENDING, REVIEW_REQUIRED)) ||
                fundingOrders.existsByCardIdAndUpdatedAtGreaterThanEqual(cardId, readStartedAt)) {
            return;
        }
        BigDecimal local = blocked ? card.getLockedAmount() : card.getRemainingAmount();
        BigDecimal delta = providerBalance.subtract(local);
        if (delta.signum() == 0) return;

        BigDecimal bucket = (blocked ? wallet.getFrozenBalance() : wallet.getAllocatedBalance()).add(delta);
        BigDecimal total = wallet.getTotalBalance().add(delta);
        if (bucket.signum() < 0 || total.signum() < 0) {
            log.error("Balance sync would make the wallet negative; needs manual review cardId={}", cardId);
            return;
        }
        if (blocked) {
            wallet.setFrozenBalance(bucket);
            card.setLockedAmount(providerBalance);
        } else {
            wallet.setAllocatedBalance(bucket);
            card.setRemainingAmount(providerBalance);
        }
        wallet.setTotalBalance(total);

        InfiniBalanceAdjustment audit = new InfiniBalanceAdjustment();
        audit.setCardId(cardId);
        audit.setUserId(ownerId);
        audit.setCardStatus(card.getStatus().name());
        audit.setPreviousBalance(local);
        audit.setProviderBalance(providerBalance);
        audit.setCreatedAt(Instant.now());
        adjustments.save(audit);
        log.info("Card balance synced from Infini cardId={} userId={}", cardId, ownerId);
    }
}
