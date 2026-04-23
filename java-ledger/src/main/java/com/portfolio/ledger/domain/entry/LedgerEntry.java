package com.portfolio.ledger.domain.entry;

import com.portfolio.ledger.domain.common.MoneyRules;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class LedgerEntry {

    private final UUID id;
    private final UUID transactionId;
    private final UUID accountId;
    private final EntryType entryType;
    private final BigDecimal amount;
    private final Instant createdAt;

    public LedgerEntry(UUID id, UUID transactionId, UUID accountId, EntryType entryType, BigDecimal amount, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.transactionId = Objects.requireNonNull(transactionId, "transactionId is required");
        this.accountId = Objects.requireNonNull(accountId, "accountId is required");
        this.entryType = Objects.requireNonNull(entryType, "entryType is required");
        this.amount = MoneyRules.normalize(amount);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public static LedgerEntry debit(UUID transactionId, UUID accountId, BigDecimal amount) {
        return new LedgerEntry(UUID.randomUUID(), transactionId, accountId, EntryType.DEBIT, amount, Instant.now());
    }

    public static LedgerEntry credit(UUID transactionId, UUID accountId, BigDecimal amount) {
        return new LedgerEntry(UUID.randomUUID(), transactionId, accountId, EntryType.CREDIT, amount, Instant.now());
    }

    public UUID id() {
        return id;
    }

    public UUID transactionId() {
        return transactionId;
    }

    public UUID accountId() {
        return accountId;
    }

    public EntryType entryType() {
        return entryType;
    }

    public BigDecimal amount() {
        return amount;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
