package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {
    Optional<Transaction> findByReference(String reference);

    @Query("SELECT t FROM Transaction t WHERE t.sourceId = :accountId OR t.destinationId = :accountId")
    Page<Transaction> findByAccountId(@Param("accountId") UUID accountId, Pageable pageable);

    @Query("SELECT COUNT(t) FROM Transaction t WHERE t.sourceId = :accountId AND t.createdAt >= :timestamp")
    long countRecentTransactions(@Param("accountId") UUID accountId, @Param("timestamp") java.time.LocalDateTime timestamp);

    @Query("SELECT t FROM Transaction t WHERE t.sourceId IN :ids OR t.destinationId IN :ids")
    Page<Transaction> findAllByEntityIds(@Param("ids") java.util.List<UUID> ids, Pageable pageable);

    @Query("SELECT t FROM Transaction t WHERE LOWER(t.reference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(t.remarks) LIKE LOWER(CONCAT('%', :query, '%'))")
    java.util.List<Transaction> searchTransactions(@Param("query") String query);

    @Query("SELECT t FROM Transaction t WHERE (t.sourceId IN :ids OR t.destinationId IN :ids) AND (LOWER(t.reference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(t.remarks) LIKE LOWER(CONCAT('%', :query, '%')))")
    java.util.List<Transaction> searchCustomerTransactions(@Param("ids") java.util.List<UUID> ids, @Param("query") String query);
}
