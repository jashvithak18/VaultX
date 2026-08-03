package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BeneficiaryRepository extends JpaRepository<Beneficiary, UUID> {
    List<Beneficiary> findByCustomerId(UUID customerId);
    boolean existsByCustomerIdAndAccountNumber(UUID customerId, String accountNumber);
}
