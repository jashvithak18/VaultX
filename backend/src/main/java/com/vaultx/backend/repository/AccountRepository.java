package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.Account;
import com.vaultx.backend.domain.model.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByAccountNumber(String accountNumber);
    List<Account> findByCustomerId(UUID customerId);
    boolean existsByAccountNumber(String accountNumber);
    Optional<Account> findByAccountNumberAndStatus(String accountNumber, AccountStatus status);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT a FROM Account a WHERE a.accountNumber = :accountNumber")
    Optional<Account> findByAccountNumberWithLock(@org.springframework.data.repository.query.Param("accountNumber") String accountNumber);

    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(a.balance), 0) FROM Account a")
    BigDecimal sumAllBalances();

    @org.springframework.data.jpa.repository.Query("SELECT a FROM Account a WHERE LOWER(a.accountNumber) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<Account> searchAccounts(@org.springframework.data.repository.query.Param("query") String query);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM Account a WHERE a.customer.id = :customerId AND LOWER(a.accountNumber) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<Account> searchCustomerAccounts(@org.springframework.data.repository.query.Param("customerId") UUID customerId, @org.springframework.data.repository.query.Param("query") String query);
}
