package com.vaultx.backend.dto.event;

import java.math.BigDecimal;
import java.util.UUID;

public record LedgerCreatedEvent(
    UUID journalEntryId,
    String reference,
    BigDecimal totalDebit,
    BigDecimal totalCredit
) {}
