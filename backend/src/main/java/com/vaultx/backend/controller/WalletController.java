package com.vaultx.backend.controller;

import com.vaultx.backend.domain.model.Wallet;
import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Tag(name = "Wallet Operations", description = "Endpoints for managing customer central payment wallets, deposits and withdrawals")
public class WalletController {

    private final WalletService walletService;

    @GetMapping("/details")
    @Operation(summary = "Get wallet details", description = "Retrieves balance and currency metadata for the active customer wallet")
    public ResponseEntity<ApiResponse<Wallet>> getWalletDetails(Principal principal) {
        Wallet wallet = walletService.getWalletDetails(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(wallet, "Wallet details retrieved"));
    }

    @PostMapping("/deposit")
    @Operation(summary = "Deposit to wallet", description = "Adds funds from an external mock payment gateway into user wallet")
    public ResponseEntity<ApiResponse<Wallet>> deposit(
            Principal principal,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false, defaultValue = "External deposit") String remarks
    ) {
        Wallet wallet = walletService.deposit(principal.getName(), amount, remarks);
        return ResponseEntity.ok(ApiResponse.success(wallet, "Deposit processed successfully"));
    }

    @PostMapping("/withdraw")
    @Operation(summary = "Withdraw from wallet", description = "Withdraws funds from wallet to external accounts under balance restrictions")
    public ResponseEntity<ApiResponse<Wallet>> withdraw(
            Principal principal,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false, defaultValue = "External withdrawal") String remarks
    ) {
        Wallet wallet = walletService.withdraw(principal.getName(), amount, remarks);
        return ResponseEntity.ok(ApiResponse.success(wallet, "Withdrawal processed successfully"));
    }
}
