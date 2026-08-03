package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.LoginSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoginSessionRepository extends JpaRepository<LoginSession, UUID> {
    List<LoginSession> findByEmailOrderByCreatedAtDesc(String email);
    List<LoginSession> findTop5ByEmailOrderByCreatedAtDesc(String email);
}
