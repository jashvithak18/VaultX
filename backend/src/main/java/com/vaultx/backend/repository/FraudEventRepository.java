package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.FraudEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface FraudEventRepository extends JpaRepository<FraudEvent, UUID> {
    List<FraudEvent> findByCustomerId(UUID customerId);
    
    long countByCustomerIdAndEventTypeAndCreatedAtAfter(
            UUID customerId, String eventType, Instant timestamp
    );

    long countByResolvedFalse();

    @org.springframework.data.jpa.repository.Query("SELECT f FROM FraudEvent f WHERE LOWER(f.eventType) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(f.details) LIKE LOWER(CONCAT('%', :query, '%'))")
    java.util.List<FraudEvent> searchFraudEvents(@org.springframework.data.repository.query.Param("query") String query);
}
