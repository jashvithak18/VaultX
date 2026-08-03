package com.vaultx.backend.dto.event;

public record NotificationRequestedEvent(
    String recipient,
    String channel,
    String title,
    String body
) {}
