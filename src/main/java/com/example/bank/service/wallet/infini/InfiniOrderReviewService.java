package com.example.bank.service.wallet.infini;

import com.example.bank.dto.request.wallet.infini.ResolveInfiniOrderRequest;
import com.example.bank.dto.response.wallet.infini.InfiniProviderCheckResponse;
import com.example.bank.dto.response.wallet.infini.InfiniReviewOrderResponse;

import java.util.List;

/** Admin handling of card creation and funding orders held for review. */
public interface InfiniOrderReviewService {

    List<InfiniReviewOrderResponse> list();

    /** Read only. */
    InfiniProviderCheckResponse check(String kind, String requestId);

    void resolve(String kind, String requestId, ResolveInfiniOrderRequest request, Long adminId);
}
