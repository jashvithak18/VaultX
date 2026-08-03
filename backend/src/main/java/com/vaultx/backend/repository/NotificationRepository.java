package com.vaultx.backend.repository;

import com.vaultx.backend.domain.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    
    List<Notification> findByRecipientEmailOrderByCreatedAtDesc(String email);

    List<Notification> findByRecipientEmailAndCategoryOrderByCreatedAtDesc(String email, String category);

    long countByRecipientEmailAndIsReadFalse(String email);

    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.recipientEmail = :email")
    void markAllAsRead(@Param("email") String email);
}
