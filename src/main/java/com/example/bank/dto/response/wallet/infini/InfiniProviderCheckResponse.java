package com.example.bank.dto.response.wallet.infini;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.math.BigDecimal;

/** What Infini reports right now for an order held for review. */
@Builder
public record InfiniProviderCheckResponse(
        @JsonProperty("card_found") boolean cardFound,
        @JsonProperty("card_status") String cardStatus,
        @JsonProperty("provider_balance") BigDecimal providerBalance,
        @JsonProperty("local_balance") BigDecimal localBalance,
        @JsonProperty("can_complete") boolean canComplete,
        @JsonProperty("can_release") boolean canRelease) {
}
