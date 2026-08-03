package com.vaultx.backend.dto.event;

import java.util.UUID;

public record FraudDetectedEvent(
    UUID customerId,
    String eventType,
    String severity,
    String details
) {}
