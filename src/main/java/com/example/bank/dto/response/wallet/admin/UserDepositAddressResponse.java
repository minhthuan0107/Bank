package com.example.bank.dto.response.wallet.admin;

import com.example.bank.dto.response.wallet.user.AssignedDepositAddressResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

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

    // Empty until an admin enters an address for this user; at most two.
    @JsonProperty("deposit_addresses")
    private List<AssignedDepositAddressResponse> depositAddresses;
}
