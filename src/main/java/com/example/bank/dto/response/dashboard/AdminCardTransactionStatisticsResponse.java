package com.example.bank.dto.response.dashboard;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
@Getter
@Builder
public class AdminCardTransactionStatisticsResponse {

    // From Infini card transactions. posted = completed purchases, pending = pending or authorized
    // purchases, failed = failed purchases, reversed = completed refunds and reversals.
    // success = posted + pending.

    @JsonProperty("success_count")
    private long successCount;

    @JsonProperty("success_amount")
    private BigDecimal successAmount;

    @JsonProperty("posted_count")
    private long postedCount;

    @JsonProperty("posted_amount")
    private BigDecimal postedAmount;

    @JsonProperty("pending_count")
    private long pendingCount;

    @JsonProperty("pending_amount")
    private BigDecimal pendingAmount;

    @JsonProperty("failed_count")
    private long failedCount;

    @JsonProperty("failed_amount")
    private BigDecimal failedAmount;

    @JsonProperty("reversed_count")
    private long reversedCount;

    @JsonProperty("reversed_amount")
    private BigDecimal reversedAmount;

    @JsonProperty("success_rate")
    private BigDecimal successRate;

    @JsonProperty("refund_rate")
    private BigDecimal refundRate;
}
