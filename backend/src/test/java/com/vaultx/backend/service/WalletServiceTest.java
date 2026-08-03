package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.*;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.repository.CustomerRepository;
import com.vaultx.backend.repository.TransactionRepository;
import com.vaultx.backend.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private LedgerService ledgerService;
    @Mock
    private KafkaProducerService kafkaProducerService;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private CacheService cacheService;

    @InjectMocks
    private WalletService walletService;

    private Customer customer;
    private Wallet wallet;

    @BeforeEach
    public void setUp() {
        customer = Customer.builder()
                .user(User.builder().email("john@example.com").build())
                .status(CustomerStatus.ACTIVE)
                .build();
        customer.setId(UUID.randomUUID());

        wallet = Wallet.builder()
                .customer(customer)
                .balance(new BigDecimal("500.0000"))
                .currency("USD")
                .build();
        wallet.setId(UUID.randomUUID());
    }

    @Test
    public void testDeposit_Success() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(walletRepository.findByCustomerId(customer.getId())).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.deposit("john@example.com", new BigDecimal("100.0000"), "Deposit test");

        assertNotNull(result);
        assertEquals(new BigDecimal("600.0000"), result.getBalance());

        verify(transactionRepository).save(any(Transaction.class));
        verify(ledgerService).post(any(Transaction.class), anyList(), anyString());
        verify(ledgerService).verifyAccountBalance(eq(wallet.getId()), any(BigDecimal.class));
        verify(kafkaProducerService).sendMoneyDeposited(any());
        verify(cacheService).evictProfile(eq("john@example.com"));
    }

    @Test
    public void testDeposit_InvalidAmount() {
        assertThrows(BadRequestException.class, () -> {
            walletService.deposit("john@example.com", BigDecimal.ZERO, "Zero deposit");
        });
    }

    @Test
    public void testWithdraw_Success() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(walletRepository.findByCustomerId(customer.getId())).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.withdraw("john@example.com", new BigDecimal("200.0000"), "Withdraw test");

        assertNotNull(result);
        assertEquals(new BigDecimal("300.0000"), result.getBalance());

        verify(transactionRepository).save(any(Transaction.class));
        verify(ledgerService).post(any(Transaction.class), anyList(), anyString());
        verify(ledgerService).verifyAccountBalance(eq(wallet.getId()), any(BigDecimal.class));
        verify(kafkaProducerService).sendMoneyWithdrawn(any());
    }

    @Test
    public void testWithdraw_InsufficientBalance() {
        when(customerRepository.findByUserEmail("john@example.com")).thenReturn(Optional.of(customer));
        when(walletRepository.findByCustomerId(customer.getId())).thenReturn(Optional.of(wallet));

        assertThrows(BadRequestException.class, () -> {
            walletService.withdraw("john@example.com", new BigDecimal("600.0000"), "Overdraft withdrawal");
        });
    }
}
