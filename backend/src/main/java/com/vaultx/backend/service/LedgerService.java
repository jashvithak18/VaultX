package com.vaultx.backend.service;

import com.vaultx.backend.domain.model.EntryType;
import com.vaultx.backend.domain.model.JournalEntry;
import com.vaultx.backend.domain.model.LedgerEntry;
import com.vaultx.backend.domain.model.Transaction;
import com.vaultx.backend.dto.LedgerEntryDto;
import com.vaultx.backend.dto.event.LedgerCreatedEvent;
import com.vaultx.backend.exception.BadRequestException;
import com.vaultx.backend.repository.JournalEntryRepository;
import com.vaultx.backend.repository.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerService {

    private final JournalEntryRepository journalEntryRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final KafkaProducerService kafkaProducerService;

    // Static Bank G/L account IDs
    public static final UUID BANK_CASH_RESERVES_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    public static final UUID BANK_FEE_REVENUE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Transactional
    public JournalEntry post(Transaction transaction, List<LedgerEntryDto> entries, String description) {
        log.info("Initiating double-entry posting for transaction reference: {}", transaction.getReference());

        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;

        for (LedgerEntryDto entry : entries) {
            if (entry.getEntryType() == EntryType.DEBIT) {
                totalDebits = totalDebits.add(entry.getAmount());
            } else {
                totalCredits = totalCredits.add(entry.getAmount());
            }
        }

        // Validate double-entry balance: total debits must equal total credits
        if (totalDebits.compareTo(totalCredits) != 0) {
            log.error("Double-entry mismatch! Debits: {}, Credits: {}", totalDebits, totalCredits);
            throw new BadRequestException("Ledger posting out of balance. Debits must equal credits.");
        }

        JournalEntry journalEntry = JournalEntry.builder()
                .transaction(transaction)
                .reference(transaction.getReference())
                .description(description)
                .reconciled(false)
                .postedAt(Instant.now())
                .build();

        JournalEntry savedJournal = journalEntryRepository.save(journalEntry);

        for (LedgerEntryDto entryDto : entries) {
            LedgerEntry ledgerEntry = LedgerEntry.builder()
                    .journalEntry(savedJournal)
                    .accountId(entryDto.getAccountId())
                    .entryType(entryDto.getEntryType())
                    .amount(entryDto.getAmount())
                    .currency(entryDto.getCurrency())
                    .createdAt(Instant.now())
                    .build();
            ledgerEntryRepository.save(ledgerEntry);
        }

        log.info("Ledger entries successfully saved for journal: {}", savedJournal.getId());

        // Publish ledger created event to Kafka
        kafkaProducerService.sendLedgerCreated(new LedgerCreatedEvent(
                savedJournal.getId(),
                savedJournal.getReference(),
                totalDebits,
                totalCredits
        ));

        return savedJournal;
    }

    @Transactional(readOnly = true)
    public boolean verifyAccountBalance(UUID accountId, BigDecimal expectedBalance) {
        BigDecimal ledgerBalance = ledgerEntryRepository.calculateBalance(accountId);
        
        // expected balance matches sum of credits - sum of debits
        // For standard assets, debit is positive and credit is negative. 
        // We calculate credits - debits. So if a user has deposits (credits) > withdraws (debits), credit sum is higher.
        // Let's check that the values match exactly
        boolean matches = ledgerBalance.compareTo(expectedBalance) == 0;
        if (!matches) {
            log.error("CRITICAL DISCREPANCY! Account: {} - Expected (DB): {}, Actual (Ledger): {}", 
                    accountId, expectedBalance, ledgerBalance);
        }
        return matches;
    }

    @Transactional
    public boolean runDailyReconciliation() {
        log.info("Running daily reconciliation audit checks...");
        BigDecimal globalDiscrepancy = ledgerEntryRepository.calculateGlobalBalanceDiscrepancy();
        
        boolean balanced = globalDiscrepancy.compareTo(BigDecimal.ZERO) == 0;
        if (balanced) {
            log.info("Daily reconciliation success: Global sum of all ledger entries balances to 0.");
        } else {
            log.error("CRITICAL RECONCILIATION FAILURE! Global discrepancy sum is: {}", globalDiscrepancy);
        }
        return balanced;
    }
}
