package com.vaultx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminMetricsResponse {
    private long totalCustomers;
    private BigDecimal totalAccountBalance;
    private BigDecimal totalFeeRevenue;
    private boolean globalReconciliationPassed;
    private long totalTransactions;
    private long unresolvedFraudAlerts;
}
