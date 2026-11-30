package com.example.bank.dto.request.wallet.infini;

import com.example.bank.common.constants.MessageKeys;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResolveInfiniOrderRequest {

    @NotBlank(message = "{" + MessageKeys.INFINI_REVIEW_DECISION_INVALID + "}")
    @Pattern(regexp = "COMPLETED|FAILED", message = "{" + MessageKeys.INFINI_REVIEW_DECISION_INVALID + "}")
    private String decision;

    @NotBlank(message = "{" + MessageKeys.INFINI_REVIEW_NOTE_REQUIRED + "}")
    @Size(min = 5, max = 500, message = "{" + MessageKeys.INFINI_REVIEW_NOTE_REQUIRED + "}")
    private String note;

    // Required to complete a top-up or withdrawal: the transaction ID shown by Infini.
    @Size(max = 100, message = "{" + MessageKeys.INFINI_REVIEW_TX_REQUIRED + "}")
    @JsonProperty("provider_tx_id")
    private String providerTxId;
}
