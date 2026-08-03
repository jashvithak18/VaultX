package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.*;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final FraudEventRepository fraudEventRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerService ledgerService;
    private final CacheService cacheService;

    @Transactional(readOnly = true)
    public UserDashboardResponse getUserDashboard(String email) {
        log.info("Fetching dashboard for user: {}", email);

        // Try reading from cache first
        UserDashboardResponse cachedDashboard = (UserDashboardResponse) cacheService.getDashboard(email);
        if (cachedDashboard != null) {
            log.debug("Dashboard read from cache for: {}", email);
            return cachedDashboard;
        }

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        Wallet wallet = walletRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        List<Account> accounts = accountRepository.findByCustomerId(customer.getId());

        // Gather all entities linked to customer (wallet ID and all bank account IDs) to fetch transaction history
        List<UUID> entityIds = new ArrayList<>();
        entityIds.add(wallet.getId());
        for (Account account : accounts) {
            entityIds.add(account.getId());
        }

        // Fetch recent 10 transactions
        List<TransactionDto> recentTransactions = transactionRepository
                .findAllByEntityIds(entityIds, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(this::mapToTransactionDto)
                .getContent();

        List<AccountDto> accountDtos = accounts.stream()
                .map(this::mapToAccountDto)
                .toList();

        UserDashboardResponse response = UserDashboardResponse.builder()
                .walletBalance(wallet.getBalance())
                .walletCurrency(wallet.getCurrency())
                .accounts(accountDtos)
                .recentTransactions(recentTransactions)
                .build();

        // Cache the dashboard
        cacheService.cacheDashboard(email, response);

        return response;
    }

    @Transactional(readOnly = true)
    public AdminMetricsResponse getAdminMetrics() {
        log.info("Calculating system wide admin metrics...");

        long totalCustomers = customerRepository.count();
        BigDecimal totalAccountBalance = accountRepository.sumAllBalances();
        BigDecimal totalWalletBalance = walletRepository.sumAllBalances();
        BigDecimal combinedBalances = totalAccountBalance.add(totalWalletBalance);

        // Fee revenue collected from G/L Fee account
        BigDecimal totalFeeRevenue = ledgerEntryRepository.calculateBalance(LedgerService.BANK_FEE_REVENUE_ID);

        // Run double-entry balance check
        boolean reconciliationPassed = ledgerService.runDailyReconciliation();

        long totalTransactions = transactionRepository.count();
        long unresolvedFraudAlerts = fraudEventRepository.countByResolvedFalse();

        return AdminMetricsResponse.builder()
                .totalCustomers(totalCustomers)
                .totalAccountBalance(combinedBalances)
                .totalFeeRevenue(totalFeeRevenue)
                .globalReconciliationPassed(reconciliationPassed)
                .totalTransactions(totalTransactions)
                .unresolvedFraudAlerts(unresolvedFraudAlerts)
                .build();
    }

    private AccountDto mapToAccountDto(Account account) {
        return AccountDto.builder()
                .id(account.getId())
                .accountNumber(account.getAccountNumber())
                .accountType(account.getAccountType().name())
                .balance(account.getBalance())
                .currency(account.getCurrency())
                .status(account.getStatus().name())
                .build();
    }

    private TransactionDto mapToTransactionDto(Transaction tx) {
        return TransactionDto.builder()
                .id(tx.getId())
                .reference(tx.getReference())
                .transactionType(tx.getTransactionType().name())
                .status(tx.getStatus().name())
                .sourceId(tx.getSourceId())
                .destinationId(tx.getDestinationId())
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .fees(tx.getFees())
                .remarks(tx.getRemarks())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
