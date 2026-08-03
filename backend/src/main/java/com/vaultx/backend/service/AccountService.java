package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.event.AccountFrozenEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.repository.AccountRepository;
import com.vaultx.backend.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final KafkaProducerService kafkaProducerService;
    private final AuditLogService auditLogService;
    private final CacheService cacheService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public Account openAccount(String email, AccountType type, String currency) {
        log.info("Opening new account type: {} for user: {}", type, email);

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        if (customer.getKycStatus() != KycStatus.APPROVED) {
            throw new BadRequestException("KYC approval is required before opening accounts");
        }

        String accountNumber = generateUniqueAccountNumber();

        Account account = Account.builder()
                .customer(customer)
                .accountNumber(accountNumber)
                .accountType(type)
                .balance(BigDecimal.ZERO)
                .currency(currency != null ? currency : "USD")
                .status(AccountStatus.ACTIVE)
                .build();

        Account savedAccount = accountRepository.save(account);
        cacheService.evictDashboard(email);

        auditLogService.log("ACCOUNT_OPENED", email, null, "Account number: " + accountNumber + " opened");

        return savedAccount;
    }

    @Transactional
    public void freezeAccount(String accountNumber, String reason) {
        log.info("Freezing account: {} - Reason: {}", accountNumber, reason);
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        account.setStatus(AccountStatus.FROZEN);
        accountRepository.save(account);

        String email = account.getCustomer().getUser().getEmail();
        cacheService.evictDashboard(email);

        kafkaProducerService.sendAccountFrozen(new AccountFrozenEvent(
                account.getId(),
                account.getCustomer().getId(),
                reason
        ));

        auditLogService.log("ACCOUNT_FROZEN", email, null, "Account: " + accountNumber + " frozen - Reason: " + reason);
    }

    @Transactional
    public void unfreezeAccount(String accountNumber) {
        log.info("Unfreezing account: {}", accountNumber);
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        account.setStatus(AccountStatus.ACTIVE);
        accountRepository.save(account);

        String email = account.getCustomer().getUser().getEmail();
        cacheService.evictDashboard(email);

        auditLogService.log("ACCOUNT_UNFROZEN", email, null, "Account: " + accountNumber + " unfrozen");
    }

    @Transactional(readOnly = true)
    public List<Account> getCustomerAccounts(String email) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        return accountRepository.findByCustomerId(customer.getId());
    }

    @Transactional(readOnly = true)
    public Account getAccountDetails(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private String generateUniqueAccountNumber() {
        String accountNumber;
        do {
            // Generate a 10 digit number: prefix VX (or 10) + 8 digits
            long randomDigits = 10000000L + secureRandom.nextLong(90000000L);
            accountNumber = "VX" + randomDigits;
        } while (accountRepository.existsByAccountNumber(accountNumber));

        return accountNumber;
    }
}
