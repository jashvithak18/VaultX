package com.vaultx.backend.controller;

import com.vaultx.backend.domain.model.Account;
import com.vaultx.backend.domain.model.AccountType;
import com.vaultx.backend.dto.AccountDto;
import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@Tag(name = "Account Management", description = "Endpoints for opening and freezing Checking, Savings, and Business accounts")
public class AccountController {

    private final AccountService accountService;

    @PostMapping("/open")
    @Operation(summary = "Open a bank account", description = "Initiates checking/savings account types under approved KYC conditions")
    public ResponseEntity<ApiResponse<AccountDto>> openAccount(
            Principal principal,
            @RequestParam AccountType type,
            @RequestParam(required = false, defaultValue = "USD") String currency
    ) {
        Account account = accountService.openAccount(principal.getName(), type, currency);
        AccountDto dto = mapToDto(account);
        return ResponseEntity.ok(ApiResponse.success(dto, "Account opened successfully"));
    }

    @GetMapping
    @Operation(summary = "List current accounts", description = "Lists all active accounts registered under current client profile")
    public ResponseEntity<ApiResponse<List<AccountDto>>> listAccounts(Principal principal) {
        List<Account> accounts = accountService.getCustomerAccounts(principal.getName());
        List<AccountDto> dtos = accounts.stream().map(this::mapToDto).toList();
        return ResponseEntity.ok(ApiResponse.success(dtos, "Accounts retrieved successfully"));
    }

    @GetMapping("/{accountNumber}")
    @Operation(summary = "Get account details", description = "Lookup specific account number metadata")
    public ResponseEntity<ApiResponse<AccountDto>> getDetails(@PathVariable String accountNumber) {
        Account account = accountService.getAccountDetails(accountNumber);
        AccountDto dto = mapToDto(account);
        return ResponseEntity.ok(ApiResponse.success(dto, "Account details retrieved"));
    }

    @PostMapping("/{accountNumber}/freeze")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Freeze bank account", description = "Locks all transaction credits and debits on selected account (Admin operation)")
    public ResponseEntity<ApiResponse<Void>> freezeAccount(
            @PathVariable String accountNumber,
            @RequestParam String reason
    ) {
        accountService.freezeAccount(accountNumber, reason);
        return ResponseEntity.ok(ApiResponse.success(null, "Account frozen successfully"));
    }

    @PostMapping("/{accountNumber}/unfreeze")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Unfreeze bank account", description = "Restores regular status code of account (Admin operation)")
    public ResponseEntity<ApiResponse<Void>> unfreezeAccount(@PathVariable String accountNumber) {
        accountService.unfreezeAccount(accountNumber);
        return ResponseEntity.ok(ApiResponse.success(null, "Account unfrozen successfully"));
    }

    private AccountDto mapToDto(Account account) {
        return AccountDto.builder()
                .id(account.getId())
                .accountNumber(account.getAccountNumber())
                .accountType(account.getAccountType().name())
                .balance(account.getBalance())
                .currency(account.getCurrency())
                .status(account.getStatus().name())
                .build();
    }
}
