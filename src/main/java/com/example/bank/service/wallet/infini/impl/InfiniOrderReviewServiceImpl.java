package com.example.bank.service.wallet.infini.impl;

import com.example.bank.common.config.infini.InfiniCardClient;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.infini.ResolveInfiniOrderRequest;
import com.example.bank.dto.response.wallet.infini.InfiniProviderCheckResponse;
import com.example.bank.dto.response.wallet.infini.InfiniReviewOrderResponse;
import com.example.bank.entity.wallet.infini.CardCreationOrder;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniFundingOrder;
import com.example.bank.entity.wallet.infini.InfiniOrderResolution;
import com.example.bank.projection.UserNameProjection;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.infini.CardCreationOrderRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.CardCreationTransactionService;
import com.example.bank.service.wallet.infini.InfiniFundingTransactionService;
import com.example.bank.service.wallet.infini.InfiniOrderReviewService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Infini is read outside database transactions; the ledgers re-check the order state under a lock. */
@Service
@RequiredArgsConstructor
@Slf4j
public class InfiniOrderReviewServiceImpl implements InfiniOrderReviewService {

    private static final String REVIEW = "REVIEW_REQUIRED";
    // A card can appear some time after the application was sent.
    static final Duration RELEASE_GRACE = Duration.ofMinutes(60);

    private final InfiniCardClient client;
    private final CardCreationOrderRepository creationOrders;
    private final InfiniFundingOrderRepository fundingOrders;
    private final InfiniCardRepository cards;
    private final UserRepository users;
    private final CardCreationTransactionService creationLedger;
    private final InfiniFundingTransactionService fundingLedger;

    @Override
    public List<InfiniReviewOrderResponse> list() {
        List<CardCreationOrder> creations = creationOrders.findTop100ByStatusOrderByCreatedAtAsc(REVIEW);
        List<InfiniFundingOrder> fundings = fundingOrders.findTop100ByStatusOrderByCreatedAtAsc(REVIEW);
        List<Long> userIds = Stream.concat(creations.stream().map(CardCreationOrder::getUserId),
                fundings.stream().map(InfiniFundingOrder::getUserId)).distinct().toList();
        Map<Long, String> names = userIds.isEmpty() ? Map.of() : users.findByIdIn(userIds).stream()
                .collect(Collectors.toMap(UserNameProjection::getId, UserNameProjection::getUsername, (a, b) -> a));
        Map<Long, InfiniCard> cardsById = cards.findAllById(
                        fundings.stream().map(InfiniFundingOrder::getCardId).distinct().toList()).stream()
                .collect(Collectors.toMap(InfiniCard::getId, Function.identity()));

        return Stream.concat(
                        creations.stream().map(o -> InfiniReviewOrderResponse.builder()
                                .kind(InfiniOrderResolution.CREATION).type("CREATE")
                                .requestId(o.getRequestId()).userId(o.getUserId())
                                .username(names.get(o.getUserId()))
                                .amount(o.getAmount()).heldAmount(o.getTotalDebit())
                                .reason(o.getReviewReason()).cardName(o.getName())
                                .createdAt(o.getCreatedAt()).build()),
                        fundings.stream().map(o -> {
                            InfiniCard card = cardsById.get(o.getCardId());
                            return InfiniReviewOrderResponse.builder()
                                    .kind(InfiniOrderResolution.FUNDING).type(o.getType())
                                    .requestId(o.getRequestId()).userId(o.getUserId())
                                    .username(names.get(o.getUserId()))
                                    .amount(o.getAmount())
                                    .heldAmount(InfiniFundingOrder.TOP_UP.equals(o.getType())
                                            ? o.getAmount() : BigDecimal.ZERO)
                                    .reason(o.getReviewReason())
                                    .cardName(card == null ? null : card.getName())
                                    .maskedCard(card == null || card.getLast4() == null
                                            ? null : "**** **** **** " + card.getLast4())
                                    .createdAt(o.getCreatedAt()).build();
                        }))
                .sorted(Comparator.comparing(InfiniReviewOrderResponse::createdAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    @Override
    public InfiniProviderCheckResponse check(String kind, String requestId) {
        client.validateConfiguration();
        if (InfiniOrderResolution.FUNDING.equals(kind)) {
            InfiniFundingOrder order = funding(requestId);
            JsonNode snapshot = read(() -> client.status(order.getProviderCardId()));
            return InfiniProviderCheckResponse.builder()
                    .cardFound(true)
                    .cardStatus(snapshot.path("status").asText(null))
                    .providerBalance(balance(snapshot))
                    .localBalance(cards.findById(order.getCardId()).map(InfiniCard::getRemainingAmount).orElse(null))
                    .canComplete(true)
                    .canRelease(true)
                    .build();
        }
        CardCreationOrder order = creation(requestId);
        JsonNode snapshot = providerCard(order);
        BigDecimal balance = snapshot == null ? null : balance(snapshot);
        return InfiniProviderCheckResponse.builder()
                .cardFound(snapshot != null)
                .cardStatus(snapshot == null ? null : snapshot.path("status").asText(null))
                .providerBalance(balance)
                .canComplete(snapshot != null && "active".equalsIgnoreCase(snapshot.path("status").asText())
                        && balance != null && balance.compareTo(order.getAmount()) <= 0)
                .canRelease(releasable(order, snapshot))
                .build();
    }

    @Override
    public void resolve(String kind, String requestId, ResolveInfiniOrderRequest request, Long adminId) {
        boolean completed = InfiniOrderResolution.COMPLETED.equals(request.getDecision());
        InfiniOrderResolution audit = new InfiniOrderResolution();
        audit.setOrderKind(kind);
        audit.setRequestId(requestId);
        audit.setAdminId(adminId);
        audit.setDecision(request.getDecision());
        audit.setNote(request.getNote().trim());
        audit.setCreatedAt(Instant.now());

        if (InfiniOrderResolution.FUNDING.equals(kind)) {
            funding(requestId);
            if (completed) {
                String txId = request.getProviderTxId() == null ? "" : request.getProviderTxId().trim();
                if (txId.isEmpty()) {
                    throw new WalletException(MessageKeys.INFINI_REVIEW_TX_REQUIRED, HttpStatus.BAD_REQUEST);
                }
                audit.setProviderTxId(txId);
            }
            fundingLedger.resolveByAdmin(requestId, audit);
        } else {
            client.validateConfiguration();
            CardCreationOrder order = creation(requestId);
            JsonNode snapshot = providerCard(order);
            if (completed) {
                if (snapshot == null) {
                    throw new WalletException(MessageKeys.INFINI_REVIEW_NOT_COMPLETABLE, HttpStatus.CONFLICT);
                }
                creationLedger.completeByAdmin(requestId, snapshot, audit);
            } else {
                if (!releasable(order, snapshot)) {
                    throw new WalletException(MessageKeys.INFINI_REVIEW_CARD_EXISTS, HttpStatus.CONFLICT);
                }
                creationLedger.failByAdmin(requestId, audit);
            }
        }
        log.info("Infini order resolved by admin kind={} requestId={} decision={} adminId={}",
                kind, requestId, request.getDecision(), adminId);
    }

    // Money may only be released when no usable card can exist at Infini.
    private static boolean releasable(CardCreationOrder order, JsonNode snapshot) {
        if (snapshot != null) return "deleted".equalsIgnoreCase(snapshot.path("status").asText());
        return order.getApplyStartedAt() == null ||
                order.getApplyStartedAt().isBefore(Instant.now().minus(RELEASE_GRACE));
    }

    // The order's card as Infini reports it, or null if the alias lookup finds none.
    private JsonNode providerCard(CardCreationOrder order) {
        String providerId = order.getProviderCardId();
        if (providerId == null) {
            List<JsonNode> matches = read(() -> client.findByAlias(order.getRequestId()));
            if (matches.isEmpty()) return null;
            // Several cards with one alias cannot be resolved here.
            if (matches.size() > 1) {
                throw new WalletException(MessageKeys.INFINI_REVIEW_NOT_COMPLETABLE, HttpStatus.CONFLICT);
            }
            providerId = matches.get(0).path("id").asText();
        }
        String id = providerId;
        return read(() -> client.status(id));
    }

    private CardCreationOrder creation(String requestId) {
        return creationOrders.findById(requestId).filter(o -> REVIEW.equals(o.getStatus()))
                .orElseThrow(() -> new WalletException(MessageKeys.INFINI_REVIEW_NOT_PENDING, HttpStatus.CONFLICT));
    }

    private InfiniFundingOrder funding(String requestId) {
        return fundingOrders.findById(requestId).filter(o -> REVIEW.equals(o.getStatus()))
                .orElseThrow(() -> new WalletException(MessageKeys.INFINI_REVIEW_NOT_PENDING, HttpStatus.CONFLICT));
    }

    private static BigDecimal balance(JsonNode snapshot) {
        try {
            return snapshot.hasNonNull("available_balance")
                    ? new BigDecimal(snapshot.get("available_balance").asText()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private interface ProviderRead<T> {
        T get() throws Exception;
    }

    // An unreadable provider must never look like "no card".
    private <T> T read(ProviderRead<T> call) {
        try {
            return call.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (Exception e) {
            log.warn("Infini review check failed reason={}", e.getClass().getSimpleName());
            throw unavailable();
        }
    }

    private static WalletException unavailable() {
        return new WalletException(MessageKeys.INFINI_FUNDING_PROVIDER_UNAVAILABLE, HttpStatus.BAD_GATEWAY);
    }
}
