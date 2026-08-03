package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.LedgerEntryDto;
import com.vaultx.backend.dto.TransferRequest;
import com.vaultx.backend.dto.event.MoneyTransferredEvent;
import com.vaultx.backend.dto.event.NotificationRequestedEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.ResourceNotFoundException;
import com.vaultx.backend.exception.UnauthorizedException;
import com.vaultx.backend.repository.AccountRepository;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerService ledgerService;
    private final RateLimitingService rateLimitingService;
    private final KafkaProducerService kafkaProducerService;
    private final AuditLogService auditLogService;
    private final CacheService cacheService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final FraudService fraudService;

    private static final BigDecimal TRANSFER_LIMIT = new BigDecimal("50000.0000");
    private static final BigDecimal FLAT_FEE = new BigDecimal("1.0000");
    private static final String DUP_PREFIX = "tx:dup:";

    @Transactional
    public Transaction transfer(String email, TransferRequest request) {
        log.info("Processing transfer request: source={}, dest={}, amount={}",
                request.getSourceAccountNumber(), request.getDestinationAccountNumber(), request.getAmount());

        Customer customer = customerRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        // Enforce request rate limit (max 5 per minute)
        rateLimitingService.checkRateLimit("tx:user:" + customer.getId(), 5, 60);

        // Limit validation
        if (request.getAmount().compareTo(TRANSFER_LIMIT) > 0) {
            throw new BadRequestException("Transfer amount exceeds the transaction limit of $50,000");
        }

        // Lock accounts in database row-level to guarantee ACID consistency
        Account source = accountRepository.findByAccountNumberWithLock(request.getSourceAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));

        Account destination = accountRepository.findByAccountNumberWithLock(request.getDestinationAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));

        // Validate ownership of source account
        if (!source.getCustomer().getId().equals(customer.getId())) {
            throw new UnauthorizedException("Unauthorized: You do not own the source account");
        }

        // Validate status
        if (source.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Source account is " + source.getStatus());
        }
        if (destination.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Destination account is not active");
        }

        BigDecimal totalCharged = request.getAmount().add(FLAT_FEE);

        // Balance validation
        if (source.getBalance().compareTo(totalCharged) < 0) {
            throw new BadRequestException("Insufficient balance. Total cost: " + totalCharged);
        }

        // Duplicate Transfer Detection using Redis with 2-minute window
        String dupKey = DUP_PREFIX + source.getId() + ":" + destination.getId() + ":" + request.getAmount();
        Boolean isDuplicate = redisTemplate.hasKey(dupKey);
        if (Boolean.TRUE.equals(isDuplicate)) {
            log.warn("Duplicate transfer blocked: source={}, dest={}, amount={}", source.getId(), destination.getId(), request.getAmount());
            throw new BadRequestException("Duplicate transfer detected. Please wait 2 minutes before retrying.");
        }
        redisTemplate.opsForValue().set(dupKey, "1", 2, TimeUnit.MINUTES);

        // Generate Transaction
        String txRef = "TX-TRF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Transaction transaction = Transaction.builder()
                .reference(txRef)
                .transactionType(TransactionType.TRANSFER)
                .status(TransactionStatus.PENDING)
                .sourceId(source.getId())
                .destinationId(destination.getId())
                .amount(request.getAmount())
                .currency(source.getCurrency())
                .fees(FLAT_FEE)
                .remarks(request.getRemarks())
                .build();
        Transaction savedTx = transactionRepository.save(transaction);

        try {
            // Deduct and credit
            source.setBalance(source.getBalance().subtract(totalCharged));
            destination.setBalance(destination.getBalance().add(request.getAmount()));
            accountRepository.save(source);
            accountRepository.save(destination);

            // Double Entry Ledger entries
            List<LedgerEntryDto> ledgerEntries = List.of(
                    LedgerEntryDto.builder()
                            .accountId(source.getId())
                            .entryType(EntryType.DEBIT)
                            .amount(totalCharged)
                            .currency(source.getCurrency())
                            .build(),
                    LedgerEntryDto.builder()
                            .accountId(destination.getId())
                            .entryType(EntryType.CREDIT)
                            .amount(request.getAmount())
                            .currency(destination.getCurrency())
                            .build(),
                    LedgerEntryDto.builder()
                            .accountId(LedgerService.BANK_FEE_REVENUE_ID)
                            .entryType(EntryType.CREDIT)
                            .amount(FLAT_FEE)
                            .currency(source.getCurrency())
                            .build()
            );
            ledgerService.post(savedTx, ledgerEntries, "Internal account transfer");

            // Verify Double Entry Ledger integrity
            ledgerService.verifyAccountBalance(source.getId(), source.getBalance());
            ledgerService.verifyAccountBalance(destination.getId(), destination.getBalance());

            // Commit Success
            savedTx.setStatus(TransactionStatus.SUCCESS);
            Transaction committedTx = transactionRepository.save(savedTx);

            // Execute asynchronous/synchronous fraud audits
            fraudService.runPostTransferFraudChecks(customer, committedTx);

            // Notify consumers via Kafka
            kafkaProducerService.sendMoneyTransferred(new MoneyTransferredEvent(
                    txRef, source.getId(), destination.getId(), request.getAmount(), source.getCurrency(), FLAT_FEE, request.getRemarks()
            ));

            // Send notification events
            String sourceEmail = source.getCustomer().getUser().getEmail();
            String destEmail = destination.getCustomer().getUser().getEmail();

            kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                    sourceEmail, "EMAIL", "Transfer Successful", "You transferred " + request.getAmount() + " to " + request.getDestinationAccountNumber()
            ));
            kafkaProducerService.sendNotificationRequested(new NotificationRequestedEvent(
                    destEmail, "EMAIL", "Payment Received", "You received " + request.getAmount() + " from " + source.getAccountNumber()
            ));

            // Evict dashboard caches to keep UI synchronized
            cacheService.evictDashboard(sourceEmail);
            cacheService.evictDashboard(destEmail);

            auditLogService.log("MONEY_TRANSFER", sourceEmail, null, "Transferred: " + request.getAmount() + " to " + destination.getAccountNumber());

            return savedTx;

        } catch (Exception e) {
            log.error("Transfer execution failed, rolling back states", e);
            savedTx.setStatus(TransactionStatus.FAILED);
            savedTx.setAuditTrail("Error during ledger posting: " + e.getMessage());
            transactionRepository.save(savedTx);
            throw e; // Triggers Spring Transaction rollback for balance updates
        }
    }
}
