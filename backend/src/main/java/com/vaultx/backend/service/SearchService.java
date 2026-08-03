package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.*;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final AuditLogRepository auditLogRepository;
    private final FraudEventRepository fraudEventRepository;

    @Transactional(readOnly = true)
    public SearchResultsResponse globalSearch(String email, String query, boolean isAdmin) {
        log.info("Executing global search query: '{}', isAdmin={}", query, isAdmin);
        
        if (query == null || query.isBlank()) {
            return new SearchResultsResponse(Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }

        List<CustomerResponse> customerList = new ArrayList<>();
        List<AccountDto> accountList = new ArrayList<>();
        List<TransactionDto> transactionList = new ArrayList<>();
        List<AuditLog> auditLogList = new ArrayList<>();
        List<FraudEvent> fraudEventList = new ArrayList<>();

        if (isAdmin) {
            // Admin Search: Full context access
            // 1. Customers
            // Use search query on customerRepository to retrieve up to 10 customers
            customerRepository.searchCustomers(query, org.springframework.data.domain.PageRequest.of(0, 10))
                    .forEach(c -> {
                        Wallet w = walletRepository.findByCustomerId(c.getId()).orElse(null);
                        BigDecimal bal = w != null ? w.getBalance() : BigDecimal.ZERO;
                        String cur = w != null ? w.getCurrency() : "USD";
                        customerList.add(mapToCustomerResponse(c, bal, cur));
                    });

            // 2. Accounts
            accountRepository.searchAccounts(query).forEach(a -> accountList.add(mapToAccountDto(a)));

            // 3. Transactions
            transactionRepository.searchTransactions(query).forEach(t -> transactionList.add(mapToTransactionDto(t)));

            // 4. Audit Logs
            auditLogList.addAll(auditLogRepository.searchAuditLogs(query));

            // 5. Fraud Events
            fraudEventList.addAll(fraudEventRepository.searchFraudEvents(query));

        } else {
            // Customer Search: Restricted to user context objects only
            Customer customer = customerRepository.findByUserEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

            Wallet wallet = walletRepository.findByCustomerId(customer.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

            List<Account> accounts = accountRepository.findByCustomerId(customer.getId());

            // 1. Accounts
            accountRepository.searchCustomerAccounts(customer.getId(), query)
                    .forEach(a -> accountList.add(mapToAccountDto(a)));

            // 2. Transactions
            List<UUID> entityIds = new ArrayList<>();
            entityIds.add(wallet.getId());
            for (Account account : accounts) {
                entityIds.add(account.getId());
            }

            transactionRepository.searchCustomerTransactions(entityIds, query)
                    .forEach(t -> transactionList.add(mapToTransactionDto(t)));
        }

        return SearchResultsResponse.builder()
                .customers(customerList)
                .accounts(accountList)
                .transactions(transactionList)
                .auditLogs(auditLogList)
                .fraudEvents(fraudEventList)
                .build();
    }

    private CustomerResponse mapToCustomerResponse(Customer customer, BigDecimal walletBalance, String currency) {
        return CustomerResponse.builder()
                .id(customer.getId())
                .email(customer.getUser().getEmail())
                .firstName(customer.getUser().getFirstName())
                .lastName(customer.getUser().getLastName())
                .phone(customer.getPhone())
                .kycStatus(customer.getKycStatus().name())
                .emailVerified(customer.isEmailVerified())
                .phoneVerified(customer.isPhoneVerified())
                .addressLine1(customer.getAddressLine1())
                .addressLine2(customer.getAddressLine2())
                .city(customer.getCity())
                .state(customer.getState())
                .postalCode(customer.getPostalCode())
                .country(customer.getCountry())
                .status(customer.getStatus().name())
                .walletBalance(walletBalance)
                .currency(currency)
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
