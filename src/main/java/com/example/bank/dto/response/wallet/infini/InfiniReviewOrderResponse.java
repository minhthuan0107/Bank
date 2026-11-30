package com.example.bank.dto.response.wallet.infini;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;

/** An order held for review. type is CREATE, TOP_UP or REDEEM. */
@Builder
public record InfiniReviewOrderResponse(
        @JsonProperty("kind") String kind,
        @JsonProperty("type") String type,
        @JsonProperty("request_id") String requestId,
        @JsonProperty("user_id") Long userId,
        @JsonProperty("username") String username,
        @JsonProperty("amount") BigDecimal amount,
        @JsonProperty("held_amount") BigDecimal heldAmount,
        @JsonProperty("reason") String reason,
        @JsonProperty("card_name") String cardName,
        @JsonProperty("masked_card") String maskedCard,
        @JsonProperty("created_at") Instant createdAt) {
}
