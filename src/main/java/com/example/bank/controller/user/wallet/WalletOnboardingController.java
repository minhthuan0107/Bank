package com.example.bank.controller.user.wallet;

import com.example.bank.common.response.ApiResponse;
import com.example.bank.dto.response.wallet.user.WalletOnboardingResponse;
import com.example.bank.common.config.security.UserDetailsImpl;
import com.example.bank.service.wallet.user.WalletOnboardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${api.prefix}/wallet/onboarding")
@RequiredArgsConstructor
public class WalletOnboardingController {

    private final WalletOnboardingService service;

    @GetMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<WalletOnboardingResponse>> getStatus(
            @AuthenticationPrincipal UserDetailsImpl currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.success(HttpStatus.OK.value(), null, service.getStatus(currentUser.getId())));
    }
}
