package com.example.bank.scheduler.infini;

import com.example.bank.common.config.infini.InfiniProperties;
import com.example.bank.repository.wallet.infini.InfiniWebhookEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Deletes old handled Infini webhook events so the table does not grow forever.
 * Deletes in small batches, each in its own transaction, to keep locks short.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InfiniWebhookCleanupScheduler {

    static final int BATCH_SIZE = 1000;
    // At most 100k rows per run; the rest is picked up the next day.
    static final int MAX_BATCHES = 100;

    private final InfiniProperties properties;
    private final InfiniWebhookEventRepository events;

    @Scheduled(cron = "${infini.webhook-cleanup-cron:0 15 3 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        try {
            cleanUp(Instant.now());
        } catch (Exception e) {
            log.error("INFINI_WEBHOOK_CLEANUP_FAILED", e);
        }
    }

    int cleanUp(Instant now) {
        int days = properties.getWebhookRetentionDays();
        if (days <= 0) {
            return 0;
        }
        Instant before = now.minus(Duration.ofDays(days));
        int total = 0;
        for (int batch = 0; batch < MAX_BATCHES; batch++) {
            int deleted = events.deleteHandledBefore(before, BATCH_SIZE);
            total += deleted;
            if (deleted < BATCH_SIZE) {
                break;
            }
        }
        if (total > 0) {
            log.info("INFINI_WEBHOOK_CLEANUP deleted={} before={}", total, before);
        }
        return total;
    }
}
