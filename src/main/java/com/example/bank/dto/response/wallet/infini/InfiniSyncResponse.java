package com.example.bank.dto.response.wallet.infini;

import com.fasterxml.jackson.annotation.JsonProperty;

public record InfiniSyncResponse(@JsonProperty("synced") int synced, @JsonProperty("failed") int failed) {
}
