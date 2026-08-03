package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.Customer;
import com.vaultx.backend.domain.model.FraudEvent;
import com.vaultx.backend.domain.model.Severity;
import com.vaultx.backend.domain.model.Transaction;
import com.vaultx.backend.dto.event.FraudDetectedEvent;
import com.vaultx.backend.repository.FraudEventRepository;
import com.vaultx.backend.repository.TransactionRepository;
import com.vaultx.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class FraudService {

    private final FraudEventRepository fraudEventRepository;
    private final TransactionRepository transactionRepository;
    private final KafkaProducerService kafkaProducerService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserRepository userRepository;

    private static final BigDecimal LARGE_TRANSACTION_THRESHOLD = new BigDecimal("10000.0000");
    private static final String FAILED_LOGIN_PREFIX = "fraud:failed:login:";

    @Transactional
    public void runPostTransferFraudChecks(Customer customer, Transaction transaction) {
        log.info("Running fraud detection checks on transaction reference: {}", transaction.getReference());

        // Rule 1: Large Transaction Alert
        if (transaction.getAmount().compareTo(LARGE_TRANSACTION_THRESHOLD) >= 0) {
            log.warn("Large transaction detected for customer: {}. Reference: {}", customer.getId(), transaction.getReference());
            triggerFraudEvent(
                    customer,
                    "LARGE_TRANSACTION",
                    Severity.MEDIUM,
                    "Transaction amount " + transaction.getAmount() + " is equal to or exceeds $10,000 threshold"
            );
        }

        // Rule 2: Transaction Velocity Check (max 3 transfers per minute)
        LocalDateTime oneMinuteAgo = LocalDateTime.now().minusMinutes(1);
        long recentCount = transactionRepository.countRecentTransactions(transaction.getSourceId(), oneMinuteAgo);
        if (recentCount > 3) {
            log.warn("Velocity limit exceeded for customer account: {}. Count: {}", transaction.getSourceId(), recentCount);
            triggerFraudEvent(
                    customer,
                    "VELOCITY_LIMIT_EXCEEDED",
                    Severity.HIGH,
                    "Customer attempted " + recentCount + " transactions in the last minute"
            );
        }
    }

    @Transactional
    public void checkLoginAttempts(String email, String ipAddress) {
        String key = FAILED_LOGIN_PREFIX + email;
        Long attempts = redisTemplate.opsForValue().increment(key);

        if (attempts != null && attempts == 1) {
            redisTemplate.expire(key, 15, TimeUnit.MINUTES);
        }

        if (attempts != null && attempts >= 3) {
            log.warn("Suspicious login activity detected: {} - IP: {}", email, ipAddress);
            
            // Lock user account
            userRepository.findByEmail(email).ifPresent(user -> {
                user.setLocked(true);
                userRepository.save(user);
                log.warn("User account locked due to 3 failed login attempts: {}", email);
            });

            triggerFraudEvent(
                    null,
                    "SUSPICIOUS_LOGIN_ATTEMPTS",
                    Severity.MEDIUM,
                    "User email " + email + " failed to log in " + attempts + " times from IP: " + ipAddress
            );
        }
    }

    @Transactional
    public void resetLoginAttempts(String email) {
        String key = FAILED_LOGIN_PREFIX + email;
        redisTemplate.delete(key);
    }

    private void triggerFraudEvent(Customer customer, String eventType, Severity severity, String details) {
        FraudEvent fraudEvent = FraudEvent.builder()
                .customer(customer)
                .eventType(eventType)
                .severity(severity)
                .details(details)
                .resolved(false)
                .build();

        fraudEventRepository.save(fraudEvent);

        UUID customerId = customer != null ? customer.getId() : null;
        kafkaProducerService.sendFraudDetected(new FraudDetectedEvent(
                customerId,
                eventType,
                severity.name(),
                details
        ));
    }
}
