package com.example.bank.service.wallet.infini;

import com.example.bank.dto.response.wallet.infini.InfiniTransactionPage;

public interface InfiniTransactionHistoryService {

    InfiniTransactionPage forUser(Long userId, InfiniTransactionQuery query, int page);

    InfiniTransactionPage forAdmin(Long userId, String username, InfiniTransactionQuery query, int page);
}
