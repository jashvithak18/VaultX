package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    
    Optional<Customer> findByUserId(UUID userId);

    @Query("SELECT c FROM Customer c WHERE c.user.email = :email")
    Optional<Customer> findByUserEmail(@Param("email") String email);

    boolean existsByPhone(String phone);

    @Query("SELECT c FROM Customer c WHERE " +
           "LOWER(c.user.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.user.firstName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.user.lastName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.phone) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Customer> searchCustomers(@Param("query") String query, Pageable pageable);
}
