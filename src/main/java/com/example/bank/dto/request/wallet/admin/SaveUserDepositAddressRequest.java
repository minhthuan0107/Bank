package com.example.bank.dto.request.wallet.admin;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaveUserDepositAddressRequest {

    @NotNull(message = "{" + MessageKeys.VALIDATION_DEPOSIT_CURRENCY_REQUIRED + "}")
    @JsonProperty("currency")
    private Stablecoin currency;

    @NotNull(message = "{" + MessageKeys.VALIDATION_DEPOSIT_NETWORK_REQUIRED + "}")
    @JsonProperty("network")
    private CryptoNetwork network;

    @NotBlank(message = "{" + MessageKeys.VALIDATION_DEPOSIT_ADDRESS_NOT_BLANK + "}")
    @Size(max = 255, message = "{" + MessageKeys.VALIDATION_DEPOSIT_ADDRESS_MAX_LENGTH + "}")
    @JsonProperty("address")
    private String address;
}
