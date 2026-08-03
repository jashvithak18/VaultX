package com.vaultx.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaultx.backend.dto.event.FraudDetectedEvent;
import com.vaultx.backend.dto.event.NotificationRequestedEvent;
import com.vaultx.backend.domain.model.Customer;
import com.vaultx.backend.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaConsumerService {

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final CustomerRepository customerRepository;

    @KafkaListener(topics = "NotificationRequested", groupId = "vaultx-banking-group")
    public void consumeNotificationRequest(String message) {
        log.info("Received notification request payload: {}", message);
        try {
            NotificationRequestedEvent event = objectMapper.readValue(message, NotificationRequestedEvent.class);
            log.info("--- NOTIFICATION DISPATCHED ---");
            log.info("Channel: {}; Recipient: {}; Title: {}; Content: {}", 
                    event.channel(), event.recipient(), event.title(), event.body());
            
            // Persist notification in database
            notificationService.createNotification(
                    event.recipient(),
                    event.title(),
                    event.body(),
                    event.channel() != null ? event.channel() : "SYSTEM"
            );
        } catch (Exception e) {
            log.error("Failed to process notification request", e);
        }
    }

    @KafkaListener(topics = "FraudDetected", groupId = "vaultx-banking-group")
    public void consumeFraudAlert(String message) {
        log.info("Received fraud alert payload: {}", message);
        try {
            FraudDetectedEvent event = objectMapper.readValue(message, FraudDetectedEvent.class);
            log.warn("!!! FRAUD SYSTEM WARNING INITIATED !!!");
            log.warn("Customer ID: {}; Event Type: {}; Severity: {}; Details: {}",
                    event.customerId(), event.eventType(), event.severity(), event.details());

            if (event.customerId() != null) {
                customerRepository.findById(event.customerId()).ifPresent(customer -> {
                    String email = customer.getUser().getEmail();
                    notificationService.createNotification(
                            email,
                            "Security Alert: Suspicious Activity",
                            "The system flagged activity: " + event.details() + ". Severity: " + event.severity(),
                            "FRAUD"
                    );
                });
            }
        } catch (Exception e) {
            log.error("Failed to process fraud alert", e);
        }
    }
}
