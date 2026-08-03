package com.vaultx.backend.dto.event;

public record AuditCreatedEvent(
    String user,
    String action,
    String ip,
    String oldValue,
    String newValue,
    String requestId
) {}
