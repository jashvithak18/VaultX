package com.vaultx.backend.controller;

import com.vaultx.backend.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@Slf4j
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Financial Reporting Management", description = "Endpoints for downloading CSV statements and audit details")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/statement/csv")
    @Operation(summary = "Download account statement in CSV format", description = "Generates and downloads a CSV spreadsheet of the specified account's transactions")
    public ResponseEntity<String> downloadCsvStatement(
            @RequestParam("accountNumber") String accountNumber,
            Authentication authentication,
            Principal principal
    ) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        String csvData = reportService.exportAccountStatementCsv(principal.getName(), accountNumber, isAdmin);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"statement_" + accountNumber + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvData);
    }
}
