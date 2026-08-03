package com.vaultx.backend.dto.event;

import java.math.BigDecimal;
import java.util.UUID;

public record MoneyTransferredEvent(
    String reference,
    UUID sourceId,
    UUID destinationId,
    BigDecimal amount,
    String currency,
    BigDecimal fees,
    String remarks
) {}
