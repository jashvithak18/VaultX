package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.Account;
import com.vaultx.backend.domain.model.Customer;
import com.vaultx.backend.domain.model.Transaction;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.exception.UnauthorizedException;
import com.vaultx.backend.repository.AccountRepository;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public String exportAccountStatementCsv(String email, String accountNumber, boolean isAdmin) {
        log.info("Generating CSV bank statement for account: {}, requestedBy={}, isAdmin={}", accountNumber, email, isAdmin);

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account number not found"));

        if (!isAdmin) {
            Customer customer = customerRepository.findByUserEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
            if (!account.getCustomer().getId().equals(customer.getId())) {
                throw new UnauthorizedException("Access Denied: You do not own this account statement");
            }
        }

        // Fetch recent 1000 transactions for statement
        List<Transaction> transactions = transactionRepository.findByAccountId(
                account.getId(), 
                PageRequest.of(0, 1000, Sort.by(Sort.Direction.DESC, "createdAt"))
        ).getContent();

        StringBuilder csv = new StringBuilder();
        csv.append("Transaction ID,Date,Reference,Type,Amount,Currency,Fees,Remarks,Status\n");

        for (Transaction tx : transactions) {
            csv.append(tx.getId()).append(",")
               .append(tx.getCreatedAt()).append(",")
               .append(tx.getReference()).append(",")
               .append(tx.getTransactionType().name()).append(",")
               .append(tx.getAmount()).append(",")
               .append(tx.getCurrency()).append(",")
               .append(tx.getFees()).append(",")
               .append(escapeCsvField(tx.getRemarks())).append(",")
               .append(tx.getStatus().name()).append("\n");
        }

        return csv.toString();
    }

    private String escapeCsvField(String field) {
        if (field == null) return "";
        if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }
}
