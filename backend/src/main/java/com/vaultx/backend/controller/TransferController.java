package com.vaultx.backend.controller;

import com.vaultx.backend.domain.model.Transaction;
import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.dto.TransferRequest;
import com.vaultx.backend.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Money Transfers", description = "Endpoints for executing internal and third party account transfers")
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    @Operation(summary = "Execute a transfer", description = "Locks records, verifies rate limits and duplicate attempts, deducts balances, and logs double-entry journals")
    public ResponseEntity<ApiResponse<Transaction>> executeTransfer(
            Principal principal,
            @Valid @RequestBody TransferRequest request
    ) {
        Transaction transaction = transferService.transfer(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(transaction, "Transfer completed successfully"));
    }
}
