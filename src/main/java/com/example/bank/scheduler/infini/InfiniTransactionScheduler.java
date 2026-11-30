package com.example.bank.scheduler.infini;

import com.example.bank.service.wallet.infini.InfiniTransactionSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class InfiniTransactionScheduler {

    private final InfiniTransactionSyncService syncService;

    @Scheduled(fixedDelayString = "${infini.transaction-sync-delay-ms:60000}")
    public void run() {
        try {
            syncService.syncDueCards();
        } catch (Exception e) {
            log.error("INFINI_TRANSACTION_SYNC_FAILED", e);
        }
    }
}
