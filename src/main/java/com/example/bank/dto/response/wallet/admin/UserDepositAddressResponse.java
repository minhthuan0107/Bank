package com.example.bank.dto.response.wallet.admin;

import com.example.bank.dto.response.wallet.user.AssignedDepositAddressResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserDepositAddressResponse {

    @JsonProperty("user_id")
    private Long userId;

    @JsonProperty("username")
    private String username;

    @JsonProperty("email")
    private String email;

    @JsonProperty("status")
    private String status;

    // Null until an admin enters an address for this user.
    @JsonProperty("deposit_address")
    private AssignedDepositAddressResponse depositAddress;
}
