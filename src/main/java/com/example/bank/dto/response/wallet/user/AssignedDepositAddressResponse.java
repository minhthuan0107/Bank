package com.example.bank.dto.response.wallet.user;

import com.example.bank.entity.wallet.UserDepositAddress;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public class AssignedDepositAddressResponse {

    @JsonProperty("currency")
    private Stablecoin currency;

    @JsonProperty("network")
    private CryptoNetwork network;

    @JsonProperty("address")
    private String address;

    @JsonProperty("updated_at")
    private Instant updatedAt;

    public static AssignedDepositAddressResponse from(UserDepositAddress address) {
        if (address == null) {
            return null;
        }
        return AssignedDepositAddressResponse.builder()
                .currency(address.getCurrency())
                .network(address.getNetwork())
                .address(address.getAddress())
                .updatedAt(address.getUpdatedAt())
                .build();
    }
}
