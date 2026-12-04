package com.example.bank.controller.admin.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.response.ApiResponse;
import com.example.bank.common.utils.LocalizationUtils;
import com.example.bank.dto.request.wallet.admin.SaveUserDepositAddressRequest;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressPageResponse;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressResponse;
import com.example.bank.service.wallet.admin.UserDepositAddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

// Each user's receiving address for deposits.
@RestController
@RequestMapping("${api.prefix}/admin/deposit-addresses")
@RequiredArgsConstructor
public class UserDepositAddressController {

    private final UserDepositAddressService service;
    private final LocalizationUtils i18n;

    /**
     * Users with their deposit address (null when not entered yet).
     * keyword matches username or email; assigned=true/false filters by whether an address exists.
     */
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDepositAddressPageResponse>> getUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean assigned,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                null,
                service.getUsers(keyword, assigned, page, size)
        ));
    }

    /**
     * Creates the user's deposit address, or replaces it if one exists.
     */
    @PutMapping("/users/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDepositAddressResponse>> saveAddress(
            @PathVariable Long userId,
            @Valid @RequestBody SaveUserDepositAddressRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                i18n.getLocalizedMessage(MessageKeys.USER_DEPOSIT_ADDRESS_SAVED),
                service.saveAddress(userId, request)
        ));
    }
}
