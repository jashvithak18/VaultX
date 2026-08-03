package com.vaultx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDashboardResponse {
    private BigDecimal walletBalance;
    private String walletCurrency;
    private List<AccountDto> accounts;
    private List<TransactionDto> recentTransactions;
}
