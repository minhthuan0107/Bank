package com.example.bank.dto.response.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniFundingOrder;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

/** One top-up or withdrawal in the history. user_id and username are only filled for admins. */
@Getter
@Builder
public class InfiniFundingHistoryItem {

    @JsonProperty("request_id")
    private String requestId;

    @JsonProperty("type")
    private String type;

    @JsonProperty("status")
    private String status;

    @JsonProperty("amount")
    private BigDecimal amount;

    @JsonProperty("card_id")
    private Long cardId;

    @JsonProperty("card_name")
    private String cardName;

    @JsonProperty("masked_card")
    private String maskedCard;

    @JsonProperty("failure_reason")
    private String failureReason;

    @JsonProperty("created_at")
    private Instant createdAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("user_id")
    private Long userId;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("username")
    private String username;

    public static InfiniFundingHistoryItem from(InfiniFundingOrder order, InfiniCard card,
                                                Long userId, String username) {
        String last4 = card == null ? null : card.getLast4();
        return InfiniFundingHistoryItem.builder()
                .requestId(order.getRequestId())
                .type(order.getType())
                .status(order.getStatus())
                .amount(order.getAmount())
                .cardId(order.getCardId())
                .cardName(card == null ? null : card.getName())
                .maskedCard(last4 == null ? "****" : "**** **** **** " + last4)
                .failureReason(InfiniFundingResponse.failureReason(order))
                .createdAt(order.getCreatedAt())
                .userId(userId)
                .username(username)
                .build();
    }
}
