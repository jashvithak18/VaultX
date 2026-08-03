package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.dto.TransferRequest;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.exception.UnauthorizedException;
import com.vaultx.backend.repository.AccountRepository;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private LedgerService ledgerService;
    @Mock
    private RateLimitingService rateLimitingService;
    @Mock
    private KafkaProducerService kafkaProducerService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private FraudService fraudService;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private TransferService transferService;

    private Customer customer;
    private Account sourceAccount;
    private Account destAccount;
    private TransferRequest request;

    @BeforeEach
    public void setUp() {
        User user = User.builder()
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .build();
        user.setId(UUID.randomUUID());

        customer = Customer.builder()
                .user(user)
                .kycStatus(KycStatus.APPROVED)
                .status(CustomerStatus.ACTIVE)
                .build();
        customer.setId(UUID.randomUUID());

        sourceAccount = Account.builder()
                .customer(customer)
                .accountNumber("VX11111111")
                .accountType(AccountType.SAVINGS)
                .balance(new BigDecimal("1000.0000"))
                .currency("USD")
                .status(AccountStatus.ACTIVE)
                .build();
        sourceAccount.setId(UUID.randomUUID());

        Customer otherCustomer = Customer.builder()
                .user(User.builder().email("jane@example.com").build())
                .kycStatus(KycStatus.APPROVED)
                .build();
        otherCustomer.setId(UUID.randomUUID());

        destAccount = Account.builder()
                .customer(otherCustomer)
                .accountNumber("VX22222222")
                .accountType(AccountType.CURRENT)
                .balance(new BigDecimal("500.0000"))
                .currency("USD")
                .status(AccountStatus.ACTIVE)
                .build();
        destAccount.setId(UUID.randomUUID());

        request = TransferRequest.builder()
                .sourceAccountNumber("VX11111111")
                .destinationAccountNumber("VX22222222")
                .amount(new BigDecimal("100.0000"))
                .remarks("Happy Transfer")
                .build();
    }

    @Test
    public void testTransfer_Success() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(accountRepository.findByAccountNumberWithLock("VX11111111")).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByAccountNumberWithLock("VX22222222")).thenReturn(Optional.of(destAccount));
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            tx.setId(UUID.randomUUID());
            return tx;
        });

        Transaction result = transferService.transfer("john@example.com", request);

        assertNotNull(result);
        assertEquals(TransactionStatus.SUCCESS, result.getStatus());
        assertEquals(new BigDecimal("899.0000"), sourceAccount.getBalance()); // balance - 100 - 1 fee
        assertEquals(new BigDecimal("600.0000"), destAccount.getBalance()); // balance + 100

        verify(rateLimitingService).checkRateLimit(eq("tx:user:" + customer.getId()), anyInt(), anyInt());
        verify(ledgerService).post(any(Transaction.class), anyList(), anyString());
        verify(ledgerService).verifyAccountBalance(eq(sourceAccount.getId()), any(BigDecimal.class));
        verify(kafkaProducerService).sendMoneyTransferred(any());
        verify(cacheService, times(2)).evictDashboard(anyString());
    }

    @Test
    public void testTransfer_InsufficientBalance() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(accountRepository.findByAccountNumberWithLock("VX11111111")).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByAccountNumberWithLock("VX22222222")).thenReturn(Optional.of(destAccount));

        // Attempting to transfer more than balance ($1000)
        request.setAmount(new BigDecimal("2000.0000"));

        assertThrows(BadRequestException.class, () -> {
            transferService.transfer("john@example.com", request);
        });
    }

    @Test
    public void testTransfer_LimitExceeded() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));

        // Limit is $50,000
        request.setAmount(new BigDecimal("60000.0000"));

        assertThrows(BadRequestException.class, () -> {
            transferService.transfer("john@example.com", request);
        });
    }

    @Test
    public void testTransfer_DuplicateTransfer() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(accountRepository.findByAccountNumberWithLock("VX11111111")).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByAccountNumberWithLock("VX22222222")).thenReturn(Optional.of(destAccount));
        when(redisTemplate.hasKey(anyString())).thenReturn(true); // Indicate duplicate request exists

        assertThrows(BadRequestException.class, () -> {
            transferService.transfer("john@example.com", request);
        });
    }

    @Test
    public void testTransfer_OwnershipFailure() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(accountRepository.findByAccountNumberWithLock("VX11111111")).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByAccountNumberWithLock("VX22222222")).thenReturn(Optional.of(destAccount));

        // Change source customer to fail ownership test
        Customer stranger = Customer.builder().build();
        stranger.setId(UUID.randomUUID());
        sourceAccount.setCustomer(stranger);

        assertThrows(UnauthorizedException.class, () -> {
            transferService.transfer("john@example.com", request);
        });
    }
}
