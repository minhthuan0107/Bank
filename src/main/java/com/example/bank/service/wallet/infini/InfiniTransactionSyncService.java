package com.example.bank.service.wallet.infini;

import com.example.bank.dto.response.wallet.infini.InfiniSyncResponse;

/** Copies card transactions (and optionally balances) from Infini. */
public interface InfiniTransactionSyncService {

    /** Syncs one card; throws if Infini could not be read, so that callers can retry. */
    void syncCard(Long cardId) throws Exception;

    /** Syncs the user's cards that were not synced in the last 30 seconds. */
    InfiniSyncResponse syncUserCards(Long userId);

    /** Scheduler: syncs the cards that have not been synced for the longest time. */
    void syncDueCards();
}
