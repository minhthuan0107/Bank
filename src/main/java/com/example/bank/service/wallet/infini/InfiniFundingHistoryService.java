package com.example.bank.service.wallet.infini;

import com.example.bank.dto.response.wallet.infini.InfiniFundingHistoryPage;

import java.time.Instant;

/** Top-up and withdrawal history of Infini cards. Every filter is optional. */
public interface InfiniFundingHistoryService {

    InfiniFundingHistoryPage forUser(Long userId, String last4, String type, String status,
                                     Instant fromTime, Instant toTime, int page);

    InfiniFundingHistoryPage forAdmin(Long userId, String username, String last4, String type, String status,
                                      Instant fromTime, Instant toTime, int page);
}
