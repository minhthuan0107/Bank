package com.example.bank.scheduler.infini;

import com.example.bank.common.config.infini.InfiniProperties;
import com.example.bank.repository.wallet.infini.InfiniWebhookEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InfiniWebhookCleanupSchedulerTest {
    @Mock InfiniProperties properties;
    @Mock InfiniWebhookEventRepository events;
    @InjectMocks InfiniWebhookCleanupScheduler scheduler;

    private final Instant now = Instant.parse("2026-12-07T20:15:00Z");

    @Test void deletesInBatchesUntilALastSmallBatch() {
        when(properties.getWebhookRetentionDays()).thenReturn(90);
        Instant before = now.minus(Duration.ofDays(90));
        when(events.deleteHandledBefore(before, 1000)).thenReturn(1000, 1000, 250);

        assertEquals(2250, scheduler.cleanUp(now));
        verify(events, times(3)).deleteHandledBefore(before, 1000);
    }

    @Test void stopsAfterTheBatchLimit() {
        when(properties.getWebhookRetentionDays()).thenReturn(90);
        when(events.deleteHandledBefore(any(), anyInt())).thenReturn(1000);

        assertEquals(100_000, scheduler.cleanUp(now));
        verify(events, times(InfiniWebhookCleanupScheduler.MAX_BATCHES)).deleteHandledBefore(any(), anyInt());
    }

    @Test void zeroRetentionKeepsEverything() {
        when(properties.getWebhookRetentionDays()).thenReturn(0);

        assertEquals(0, scheduler.cleanUp(now));
        verifyNoInteractions(events);
    }
}
