package com.vaultx.backend.dto;

import com.vaultx.backend.domain.model.AuditLog;
import com.vaultx.backend.domain.model.FraudEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultsResponse {
    private List<CustomerResponse> customers;
    private List<AccountDto> accounts;
    private List<TransactionDto> transactions;
    private List<AuditLog> auditLogs;
    private List<FraudEvent> fraudEvents;
}
