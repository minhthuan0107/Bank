package com.example.bank.dto.response.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

/** One card transaction. user_id and username are only filled for admins. */
@Getter
@Builder
public class InfiniTransactionItem {

    @JsonProperty("id")
    private Long id;
    @JsonProperty("card_id")
    private Long cardId;
    @JsonProperty("card_name")
    private String cardName;
    @JsonProperty("masked_card")
    private String maskedCard;
    @JsonProperty("type")
    private String type;
    @JsonProperty("status")
    private String status;
    @JsonProperty("amount")
    private BigDecimal amount;
    @JsonProperty("fee")
    private BigDecimal fee;
    @JsonProperty("currency")
    private String currency;
    @JsonProperty("merchant")
    private String merchant;
    @JsonProperty("transaction_amount")
    private BigDecimal transactionAmount;
    @JsonProperty("transaction_currency")
    private String transactionCurrency;
    @JsonProperty("transaction_time")
    private Instant transactionTime;
    @JsonProperty("settled_at")
    private Instant settledAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("user_id")
    private Long userId;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("username")
    private String username;

    public static InfiniTransactionItem from(InfiniCardTransaction t, InfiniCard card, Long userId, String username) {
        String last4 = card == null ? null : card.getLast4();
        return InfiniTransactionItem.builder()
                .id(t.getId())
                .cardId(t.getCardId())
                .cardName(card == null ? null : card.getName())
                .maskedCard(last4 == null ? "****" : "**** **** **** " + last4)
                .type(t.getType())
                .status(t.getStatus())
                .amount(t.getAmount())
                .fee(t.getFee())
                .currency(t.getCurrency())
                .merchant(t.getMerchant())
                .transactionAmount(t.getTransactionAmount())
                .transactionCurrency(t.getTransactionCurrency())
                .transactionTime(t.getTransactionTime())
                .settledAt(t.getSettledAt())
                .userId(userId)
                .username(username)
                .build();
    }
}
