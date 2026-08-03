package com.vaultx.backend.dto.event;

import java.math.BigDecimal;
import java.util.UUID;

public record MoneyWithdrawnEvent(
    String reference,
    UUID accountId,
    BigDecimal amount,
    String currency
) {}
