package com.portfolio.ledger.infrastructure.persistence.entity;

import com.portfolio.ledger.domain.entry.EntryType;
import com.portfolio.ledger.domain.entry.LedgerEntry;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries", schema = "ledger")
public class LedgerEntryEntity {

    @Id
    @Column(nullable = false)
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 16)
    private EntryType entryType;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntryEntity() {
    }

    public LedgerEntryEntity(UUID id, UUID transactionId, UUID accountId, EntryType entryType, BigDecimal amount, Instant createdAt) {
        this.id = id;
        this.transactionId = transactionId;
        this.accountId = accountId;
        this.entryType = entryType;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    public static LedgerEntryEntity fromDomain(LedgerEntry entry) {
        return new LedgerEntryEntity(
                entry.id(),
                entry.transactionId(),
                entry.accountId(),
                entry.entryType(),
                entry.amount(),
                entry.createdAt()
        );
    }
}
