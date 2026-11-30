package com.example.bank.service.wallet.user;

import com.example.bank.dto.response.wallet.user.WalletOnboardingResponse;

public interface WalletOnboardingService {

    WalletOnboardingResponse getStatus(Long userId);

    /** Throws unless the user has a wallet address and at least one approved deposit. */
    void requireCardEligibility(Long userId);
}
