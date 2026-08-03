package com.vaultx.backend.dto.event;

import java.util.UUID;

public record UserCreatedEvent(
    UUID id,
    String email,
    String firstName,
    String lastName
) {}
