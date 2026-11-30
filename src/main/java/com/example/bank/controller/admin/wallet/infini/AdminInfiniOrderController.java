package com.example.bank.controller.admin.wallet.infini;

import com.example.bank.common.response.ApiResponse;
import com.example.bank.common.config.security.UserDetailsImpl;
import com.example.bank.dto.request.wallet.infini.ResolveInfiniOrderRequest;
import com.example.bank.dto.response.wallet.infini.InfiniProviderCheckResponse;
import com.example.bank.dto.response.wallet.infini.InfiniReviewOrderResponse;
import com.example.bank.service.wallet.infini.InfiniOrderReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Orders held for review. kind is CREATION or FUNDING. */
@RestController
@RequestMapping("${api.prefix}/admin/infini-orders")
@RequiredArgsConstructor
@Validated
public class AdminInfiniOrderController {

    private static final String KIND = "CREATION|FUNDING";

    private final InfiniOrderReviewService service;

    @GetMapping("/review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<InfiniReviewOrderResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), null, service.list()));
    }

    @GetMapping("/review/{kind}/{requestId}/check")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<InfiniProviderCheckResponse>> check(
            @PathVariable @Pattern(regexp = KIND) String kind,
            @PathVariable String requestId) {
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), null, service.check(kind, requestId)));
    }

    @PostMapping("/review/{kind}/{requestId}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> resolve(
            @PathVariable @Pattern(regexp = KIND) String kind,
            @PathVariable String requestId,
            @Valid @RequestBody ResolveInfiniOrderRequest request,
            @AuthenticationPrincipal UserDetailsImpl currentUser) {
        service.resolve(kind, requestId, request, currentUser.getId());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), null, null));
    }
}
