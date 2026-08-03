package com.vaultx.backend.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    private Transaction transaction;

    @Column(name = "reference", nullable = false, length = 100)
    private String reference;

    @Column(name = "description")
    private String description;

    @Builder.Default
    @Column(name = "reconciled", nullable = false)
    private boolean reconciled = false;

    @Builder.Default
    @Column(name = "posted_at", nullable = false, updatable = false)
    private Instant postedAt = Instant.now();
}
