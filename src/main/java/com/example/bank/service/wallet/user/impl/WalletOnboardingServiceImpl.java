package com.example.bank.service.wallet.user.impl;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.response.wallet.user.WalletOnboardingResponse;
import com.example.bank.enums.wallet.DepositOrderStatus;
import com.example.bank.repository.wallet.DepositOrderRepository;
import com.example.bank.repository.wallet.WalletExternalAddressRepository;
import com.example.bank.service.wallet.user.WalletOnboardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletOnboardingServiceImpl implements WalletOnboardingService {

    private final WalletExternalAddressRepository addresses;
    private final DepositOrderRepository deposits;

    @Override
    @Transactional(readOnly = true)
    public WalletOnboardingResponse getStatus(Long userId) {
        boolean address = hasAddress(userId);
        boolean completed = hasApprovedDeposit(userId);
        boolean pending = !completed && deposits.existsByUserIdAndStatus(userId, DepositOrderStatus.PENDING);
        return new WalletOnboardingResponse(address, completed, pending, address && completed);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireCardEligibility(Long userId) {
        if (!hasAddress(userId)) {
            throw new WalletException(MessageKeys.CARD_CREATION_ADDRESS_REQUIRED, HttpStatus.BAD_REQUEST);
        }
        if (!hasApprovedDeposit(userId)) {
            throw new WalletException(MessageKeys.CARD_CREATION_DEPOSIT_REQUIRED, HttpStatus.BAD_REQUEST);
        }
    }

    private boolean hasAddress(Long userId) {
        return addresses.findByUserId(userId).isPresent();
    }

    // Only a deposit approved by an admin counts.
    private boolean hasApprovedDeposit(Long userId) {
        return deposits.existsByUserIdAndStatus(userId, DepositOrderStatus.SUCCESS);
    }
}
