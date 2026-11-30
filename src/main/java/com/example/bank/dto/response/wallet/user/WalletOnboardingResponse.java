package com.example.bank.dto.response.wallet.user;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What a user still has to do before applying for a card. */
public record WalletOnboardingResponse(
        @JsonProperty("address_configured") boolean addressConfigured,
        @JsonProperty("deposit_completed") boolean depositCompleted,
        @JsonProperty("deposit_pending") boolean depositPending,
        @JsonProperty("can_apply_card") boolean canApplyCard) {
}
