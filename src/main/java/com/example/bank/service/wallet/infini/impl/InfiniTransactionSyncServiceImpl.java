package com.example.bank.service.wallet.infini.impl;

import com.example.bank.common.config.infini.InfiniCardClient;
import com.example.bank.common.config.infini.InfiniProperties;
import com.example.bank.dto.response.wallet.infini.InfiniSyncResponse;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.service.wallet.infini.InfiniTransactionLedger;
import com.example.bank.service.wallet.infini.InfiniTransactionSyncService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Network calls are made outside database transactions. */
@Service
@RequiredArgsConstructor
@Slf4j
public class InfiniTransactionSyncServiceImpl implements InfiniTransactionSyncService {

    private static final int MAX_PAGES = 50;
    private static final Duration USER_COOLDOWN = Duration.ofSeconds(30);
    private static final Duration SCHEDULED_AGE = Duration.ofMinutes(5);

    private final InfiniProperties properties;
    private final InfiniCardClient client;
    private final InfiniCardRepository cards;
    private final InfiniTransactionLedger ledger;

    @Override
    public void syncCard(Long cardId) throws Exception {
        InfiniCard card = ledger.startSync(cardId);
        List<InfiniCardTransaction> items = new ArrayList<>();
        Instant now = Instant.now();
        int skipped = 0;
        for (int page = 1; ; page++) {
            JsonNode data = client.transactions(card.getInfiniCardId(), page);
            JsonNode list = data.path("transactions");
            if (!list.isArray()) throw new IllegalStateException("Unexpected Infini transaction response");
            for (JsonNode node : list) {
                InfiniCardTransaction item = parse(node, card, now);
                if (item == null) skipped++;
                else items.add(item);
            }
            int totalPages = data.path("total_pages").asInt(1);
            if (page >= totalPages) break;
            if (page >= MAX_PAGES) throw new IllegalStateException("Too many transaction pages");
        }
        if (skipped > 0) log.warn("Unreadable Infini transactions skipped cardId={} count={}", cardId, skipped);
        ledger.replaceTransactions(cardId, items);

        if (properties.isBalanceSyncEnabled()) syncBalance(card);
    }

    private void syncBalance(InfiniCard card) throws Exception {
        Instant readStartedAt = Instant.now();
        JsonNode status = client.status(card.getInfiniCardId());
        String state = status.path("status").asText().toLowerCase(Locale.ROOT);
        if (!card.getInfiniCardId().equals(status.path("id").asText()) ||
                !("active".equals(state) || "suspend".equals(state)) ||
                !"USD".equals(status.path("currency").asText())) {
            return;
        }
        BigDecimal balance = decimal(status, "available_balance");
        if (balance != null) ledger.reconcileBalance(card.getId(), balance, readStartedAt);
    }

    @Override
    public InfiniSyncResponse syncUserCards(Long userId) {
        client.validateConfiguration();
        return syncAll(cards.findUserIdsToSync(userId, Instant.now().minus(USER_COOLDOWN), PageRequest.of(0, 20)));
    }

    @Override
    public void syncDueCards() {
        if (!properties.isEnabled()) return;
        syncAll(cards.findIdsToSync(Instant.now().minus(SCHEDULED_AGE), PageRequest.of(0, 10)));
    }

    private InfiniSyncResponse syncAll(List<Long> ids) {
        int synced = 0;
        int failed = 0;
        for (Long id : ids) {
            try {
                syncCard(id);
                synced++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                failed++;
                log.warn("Card transaction sync failed cardId={} reason={}", id, e.getClass().getSimpleName());
            }
        }
        return new InfiniSyncResponse(synced, failed);
    }

    // The docs show "Consume"/"Completed" here and lower case in webhooks: stored lower case.
    static InfiniCardTransaction parse(JsonNode node, InfiniCard card, Instant syncedAt) {
        String type = lower(node, "type");
        String status = lower(node, "status");
        BigDecimal amount = decimal(node, "amount");
        if (type.isEmpty() || status.isEmpty() || amount == null) return null;
        InfiniCardTransaction item = new InfiniCardTransaction();
        item.setCardId(card.getId());
        item.setUserId(card.getUserId());
        item.setType(limit(type, 30));
        item.setStatus(limit(status, 30));
        item.setAmount(amount);
        item.setFee(decimal(node, "fee"));
        item.setCurrency(text(node.path("currency"), 10));
        JsonNode merchant = node.path("merchant");
        item.setMerchant(text(merchant.isObject() ? merchant.path("name") : merchant, 255));
        item.setTransactionAmount(decimal(node, "transaction_amount"));
        item.setTransactionCurrency(text(node.path("transaction_currency"), 10));
        Instant time = time(node.path("transaction_time"));
        item.setTransactionTime(time != null ? time : time(node.path("created_at")));
        item.setSettledAt(time(node.path("settled_at")));
        item.setSyncedAt(syncedAt);
        return item;
    }

    private static String lower(JsonNode node, String field) {
        return node.path(field).asText("").trim().toLowerCase(Locale.ROOT);
    }

    private static String limit(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static String text(JsonNode node, int max) {
        String value = node.isValueNode() && !node.isNull() ? node.asText().trim() : "";
        return value.isEmpty() ? null : limit(value, max);
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isValueNode() || value.isNull() || value.asText().isBlank()) return null;
        try {
            return new BigDecimal(value.asText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // Unix seconds or milliseconds (the unit is not documented), or an ISO-8601 string.
    static Instant time(JsonNode node) {
        if (!node.isValueNode() || node.isNull()) return null;
        String value = node.asText().trim();
        try {
            if (value.matches("\\d{1,19}")) {
                long number = Long.parseLong(value);
                if (number <= 0) return null;
                return number > 100_000_000_000L ? Instant.ofEpochMilli(number) : Instant.ofEpochSecond(number);
            }
            return value.isEmpty() ? null : Instant.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
