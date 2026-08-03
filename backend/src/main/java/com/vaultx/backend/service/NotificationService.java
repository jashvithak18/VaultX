package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.Notification;
import com.vaultx.backend.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional
    public Notification createNotification(String recipientEmail, String title, String message, String category) {
        log.info("Creating notification: recipient={}, category={}, title={}", recipientEmail, category, title);
        Notification notification = Notification.builder()
                .recipientEmail(recipientEmail)
                .title(title)
                .message(message)
                .category(category)
                .isRead(false)
                .build();
        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotifications(String email) {
        return notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(email);
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByCategory(String email, String category) {
        return notificationRepository.findByRecipientEmailAndCategoryOrderByCreatedAtDesc(email, category);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {
        return notificationRepository.countByRecipientEmailAndIsReadFalse(email);
    }

    @Transactional
    public void markAsRead(UUID id) {
        notificationRepository.findById(id).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
            log.debug("Notification marked as read: {}", id);
        });
    }

    @Transactional
    public void markAllAsRead(String email) {
        notificationRepository.markAllAsRead(email);
        log.info("All notifications marked as read for: {}", email);
    }

    @Transactional
    public void deleteNotification(UUID id) {
        notificationRepository.deleteById(id);
        log.info("Notification deleted: {}", id);
    }
}
