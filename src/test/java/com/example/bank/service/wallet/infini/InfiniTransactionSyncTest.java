package com.example.bank.service.wallet.infini;

import com.example.bank.common.config.infini.InfiniCardClient;
import com.example.bank.common.config.infini.InfiniProperties;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.service.wallet.infini.impl.InfiniTransactionSyncServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InfiniTransactionSyncTest {
    @Mock InfiniProperties properties;
    @Mock InfiniCardClient client;
    @Mock InfiniCardRepository cards;
    @Mock InfiniTransactionLedger ledger;
    @InjectMocks InfiniTransactionSyncServiceImpl service;
    @Captor ArgumentCaptor<List<InfiniCardTransaction>> saved;
    final ObjectMapper json = new ObjectMapper();

    @BeforeEach void setup() {
        lenient().when(ledger.startSync(9L)).thenReturn(
                InfiniCard.builder().id(9L).userId(1L).infiniCardId("infini-9").build());
    }

    // Field names and example values from the Card API docs.
    private static final String ITEM = "{\"card_id\":\"infini-9\",\"type\":\"Consume\",\"amount\":\"12.34\"," +
            "\"fee\":\"0.12\",\"status\":\"Completed\",\"currency\":\"USD\",\"merchant\":\"Example Store\"," +
            "\"transaction_time\":1710000000,\"transaction_currency\":\"EUR\",\"transaction_amount\":\"11.20\"," +
            "\"settled_at\":1710000003}";

    @Test void readsEveryPageAndStoresNormalizedRows() throws Exception {
        when(client.transactions("infini-9", 1)).thenReturn(
                json.readTree("{\"transactions\":[" + ITEM + "],\"total_pages\":2}"));
        when(client.transactions("infini-9", 2)).thenReturn(
                json.readTree("{\"transactions\":[{\"type\":\"refund\"}],\"total_pages\":2}"));
        service.syncCard(9L);
        verify(ledger).replaceTransactions(eq(9L), saved.capture());
        assertEquals(1, saved.getValue().size()); // The unreadable row is skipped.
        var row = saved.getValue().get(0);
        assertEquals("consume", row.getType());
        assertEquals("completed", row.getStatus());
        assertEquals("Example Store", row.getMerchant());
        assertEquals(0, row.getAmount().compareTo(new BigDecimal("12.34")));
        assertEquals(Instant.ofEpochSecond(1710000000), row.getTransactionTime());
        assertEquals(1L, row.getUserId());
        verify(client, never()).status(any()); // Balance sync is off by default.
    }

    @Test void failedPageStoresNothing() throws Exception {
        when(client.transactions("infini-9", 1)).thenThrow(new HttpTimeoutException("timeout"));
        assertThrows(HttpTimeoutException.class, () -> service.syncCard(9L));
        verify(ledger, never()).replaceTransactions(any(), any());
    }

    @Test void balanceSyncUsesTheProviderBalanceWhenEnabled() throws Exception {
        when(properties.isBalanceSyncEnabled()).thenReturn(true);
        when(client.transactions("infini-9", 1)).thenReturn(json.readTree("{\"transactions\":[],\"total_pages\":0}"));
        when(client.status("infini-9")).thenReturn(json.readTree(
                "{\"id\":\"infini-9\",\"status\":\"active\",\"currency\":\"USD\",\"available_balance\":\"7.5\"}"));
        service.syncCard(9L);
        verify(ledger).reconcileBalance(eq(9L), eq(new BigDecimal("7.5")), any());
    }

    @Test void balanceOfAnUnusableStatusIsIgnored() throws Exception {
        when(properties.isBalanceSyncEnabled()).thenReturn(true);
        when(client.transactions("infini-9", 1)).thenReturn(json.readTree("{\"transactions\":[],\"total_pages\":0}"));
        when(client.status("infini-9")).thenReturn(json.readTree(
                "{\"id\":\"infini-9\",\"status\":\"deleted\",\"currency\":\"USD\",\"available_balance\":\"0\"}"));
        service.syncCard(9L);
        verify(ledger, never()).reconcileBalance(any(), any(), any());
    }
}
