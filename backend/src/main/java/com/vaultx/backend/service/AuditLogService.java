package com.vaultx.backend.service;

import com.vaultx.backend.context.RequestContext;
import com.vaultx.backend.domain.model.AuditLog;
import com.vaultx.backend.dto.event.AuditCreatedEvent;
import com.vaultx.backend.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final KafkaProducerService kafkaProducerService;

    @Transactional
    public void log(String action, String performedBy, String ipAddress, String details) {
        log(action, performedBy, ipAddress, null, null, details);
    }

    @Transactional
    public void log(String action, String performedBy, String ipAddress, String oldValue, String newValue, String details) {
        String requestId = RequestContext.getRequestId();
        log.info("Audit log: Action={}, PerformedBy={}, IP={}, RequestId={}", action, performedBy, ipAddress, requestId);

        AuditLog auditLog = AuditLog.builder()
                .action(action)
                .performedBy(performedBy)
                .ipAddress(ipAddress)
                .oldValue(oldValue)
                .newValue(newValue)
                .requestId(requestId)
                .details(details)
                .build();

        auditLogRepository.save(auditLog);

        // Dispatch audit notification to Kafka topic
        kafkaProducerService.sendAuditCreated(new AuditCreatedEvent(
                performedBy,
                action,
                ipAddress,
                oldValue,
                newValue,
                requestId
        ));
    }
}
