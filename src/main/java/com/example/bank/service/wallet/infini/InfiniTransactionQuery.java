package com.example.bank.service.wallet.infini;

import java.time.Instant;

/** Filters of a transaction search; every field is optional. */
public record InfiniTransactionQuery(String last4, String merchant, String type, String status,
                                     Instant fromTime, Instant toTime) {
}
