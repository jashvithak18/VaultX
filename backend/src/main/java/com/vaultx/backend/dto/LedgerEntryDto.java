package com.vaultx.backend.dto;

import com.vaultx.backend.domain.model.EntryType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerEntryDto {
    private UUID accountId;
    private EntryType entryType;
    private BigDecimal amount;
    private String currency;
}
