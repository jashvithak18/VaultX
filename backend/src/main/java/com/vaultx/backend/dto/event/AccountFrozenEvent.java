package com.vaultx.backend.dto.event;

import java.util.UUID;

public record AccountFrozenEvent(
    UUID accountId,
    UUID customerId,
    String reason
) {}
