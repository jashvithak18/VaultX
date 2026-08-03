package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.LedgerEntryDto;
import com.vaultx.backend.dto.event.MoneyDepositedEvent;
import com.vaultx.backend.dto.event.MoneyWithdrawnEvent;
import com.vaultx.backend.dto.event.NotificationRequestedEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.TransactionRepository;
import com.vaultx.backend.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerService ledgerService;
    private final KafkaProducerService kafkaProducerService;
    private final AuditLogService auditLogService;
    private final CacheService cacheService;

    @Transactional
    public Wallet deposit(String email, BigDecimal amount, String remarks) {
        log.info("Processing wallet deposit: {} for customer email: {}", amount, email);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Deposit amount must be greater than zero");
        }

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        Wallet wallet = walletRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        // Generate Transaction Log
        String txRef = "TX-DEP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Transaction transaction = Transaction.builder()
                .reference(txRef)
                .transactionType(TransactionType.DEPOSIT)
                .status(TransactionStatus.SUCCESS)
                .destinationId(wallet.getId())
                .amount(amount)
                .currency(wallet.getCurrency())
                .fees(BigDecimal.ZERO)
                .remarks(remarks)
                .build();
        transactionRepository.save(transaction);

        // Update Wallet Balance
        wallet.setBalance(wallet.getBalance().add(amount));
        Wallet savedWallet = walletRepository.save(wallet);

        // Double entry: Debit CASH_RESERVES, Credit WALLET
        List<LedgerEntryDto> ledgerEntries = List.of(
                LedgerEntryDto.builder()
                        .accountId(LedgerService.BANK_CASH_RESERVES_ID)
                        .entryType(EntryType.DEBIT)
                        .amount(amount)
                        .currency(wallet.getCurrency())
                        .build(),
                LedgerEntryDto.builder()
                        .accountId(wallet.getId())
                        .entryType(EntryType.CREDIT)
                        .amount(amount)
                        .currency(wallet.getCurrency())
                        .build()
        );
        ledgerService.post(transaction, ledgerEntries, "Wallet deposit from external source");

        // Reconciliation verification
        ledgerService.verifyAccountBalance(wallet.getId(), wallet.getBalance());

        // Publish events
        kafkaProducerService.sendMoneyDeposited(new MoneyDepositedEvent(
                txRef, wallet.getId(), amount, wallet.getCurrency()
        ));
        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "EMAIL", "Wallet Deposit Success", "Your deposit of " + amount + " " + wallet.getCurrency() + " was successful."
        ));

        // Evict profile caches
        cacheService.evictProfile(email);
        cacheService.evictDashboard(email);

        auditLogService.log("WALLET_DEPOSIT", email, null, "Deposited: " + amount + " to wallet " + wallet.getId());

        return savedWallet;
    }

    @Transactional
    public Wallet withdraw(String email, BigDecimal amount, String remarks) {
        log.info("Processing wallet withdrawal: {} for customer email: {}", amount, email);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Withdrawal amount must be greater than zero");
        }

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        Wallet wallet = walletRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new BadRequestException("Insufficient balance in wallet");
        }

        // Generate Transaction Log
        String txRef = "TX-WTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Transaction transaction = Transaction.builder()
                .reference(txRef)
                .transactionType(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.SUCCESS)
                .sourceId(wallet.getId())
                .amount(amount)
                .currency(wallet.getCurrency())
                .fees(BigDecimal.ZERO)
                .remarks(remarks)
                .build();
        transactionRepository.save(transaction);

        // Update Wallet Balance
        wallet.setBalance(wallet.getBalance().subtract(amount));
        Wallet savedWallet = walletRepository.save(wallet);

        // Double entry: Debit WALLET, Credit CASH_RESERVES
        List<LedgerEntryDto> ledgerEntries = List.of(
                LedgerEntryDto.builder()
                        .accountId(wallet.getId())
                        .entryType(EntryType.DEBIT)
                        .amount(amount)
                        .currency(wallet.getCurrency())
                        .build(),
                LedgerEntryDto.builder()
                        .accountId(LedgerService.BANK_CASH_RESERVES_ID)
                        .entryType(EntryType.CREDIT)
                        .amount(amount)
                        .currency(wallet.getCurrency())
                        .build()
        );
        ledgerService.post(transaction, ledgerEntries, "Wallet withdrawal to external source");

        // Reconciliation verification
        ledgerService.verifyAccountBalance(wallet.getId(), wallet.getBalance());

        // Publish events
        kafkaProducerService.sendMoneyWithdrawn(new MoneyWithdrawnEvent(
                txRef, wallet.getId(), amount, wallet.getCurrency()
        ));
        kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                email, "EMAIL", "Wallet Withdrawal Success", "Your withdrawal of " + amount + " " + wallet.getCurrency() + " was processed."
        ));

        // Evict profile caches
        cacheService.evictProfile(email);
        cacheService.evictDashboard(email);

        auditLogService.log("WALLET_WITHDRAWAL", email, null, "Withdrew: " + amount + " from wallet " + wallet.getId());

        return savedWallet;
    }

    @Transactional(readOnly = true)
    public Wallet getWalletDetails(String email) {
        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        return walletRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));
    }
}
