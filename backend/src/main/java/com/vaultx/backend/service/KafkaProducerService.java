package com.vaultx.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaultx.backend.dto.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaProducerService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    private void sendEvent(String topic, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            log.info("Publishing event to topic {}: {}", topic, payload);
            kafkaTemplate.send(topic, payload);
        } catch (Exception e) {
            log.error("Failed to publish event to topic {}", topic, e);
        }
    }

    public void sendUserCreated(UserCreatedEvent event) {
        sendEvent("UserCreated", event);
    }

    public void sendMoneyTransferred(MoneyTransferredEvent event) {
        sendEvent("MoneyTransferred", event);
    }

    public void sendMoneyDeposited(MoneyDepositedEvent event) {
        sendEvent("MoneyDeposited", event);
    }

    public void sendMoneyWithdrawn(MoneyWithdrawnEvent event) {
        sendEvent("MoneyWithdrawn", event);
    }

    public void sendAccountFrozen(AccountFrozenEvent event) {
        sendEvent("AccountFrozen", event);
    }

    public void sendFraudDetected(FraudDetectedEvent event) {
        sendEvent("FraudDetected", event);
    }

    public void sendNotificationRequested(NotificationRequestedEvent event) {
        sendEvent("NotificationRequested", event);
    }

    public void sendLedgerCreated(LedgerCreatedEvent event) {
        sendEvent("LedgerCreated", event);
    }

    public void sendAuditCreated(AuditCreatedEvent event) {
        sendEvent("AuditCreated", event);
    }
}
