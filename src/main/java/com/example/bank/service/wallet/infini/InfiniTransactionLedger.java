package com.example.bank.service.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Database changes of a transaction sync, each in its own short transaction. */
public interface InfiniTransactionLedger {

    /** Marks the card as synced now and returns it. */
    InfiniCard startSync(Long cardId);

    /** Replaces the stored transactions of a card. An empty list never erases existing history. */
    void replaceTransactions(Long cardId, List<InfiniCardTransaction> transactions);

    /**
     * Sets the card balance to the one Infini reported and moves the difference in the owner's wallet
     * (total and allocated, or total and frozen while locked; available never changes).
     * Does nothing if a top-up or withdrawal is unresolved or changed since readStartedAt.
     */
    void reconcileBalance(Long cardId, BigDecimal providerBalance, Instant readStartedAt);
}
