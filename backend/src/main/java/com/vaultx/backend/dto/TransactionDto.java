package com.vaultx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionDto {
    private UUID id;
    private String reference;
    private String transactionType;
    private String status;
    private UUID sourceId;
    private UUID destinationId;
    private BigDecimal amount;
    private String currency;
    private BigDecimal fees;
    private String remarks;
    private LocalDateTime createdAt;
}
