package com.portfolio.ledger.domain.transaction;

import com.portfolio.ledger.domain.common.MoneyRules;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class LedgerTransaction {

    private final UUID id;
    private final TransactionType transactionType;
    private final UUID fromAccountId;
    private final UUID toAccountId;
    private final BigDecimal amount;
    private TransactionStatus status;
    private final String idempotencyKey;
    private final Instant createdAt;
    private Instant completedAt;
    private String failureReason;
    private final String requestId;

    public LedgerTransaction(
            UUID id,
            TransactionType transactionType,
            UUID fromAccountId,
            UUID toAccountId,
            BigDecimal amount,
            TransactionStatus status,
            String idempotencyKey,
            Instant createdAt,
            Instant completedAt,
            String failureReason,
            String requestId
    ) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.transactionType = Objects.requireNonNull(transactionType, "transactionType is required");
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = MoneyRules.normalize(amount);
        this.status = Objects.requireNonNull(status, "status is required");
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.completedAt = completedAt;
        this.failureReason = failureReason;
        this.requestId = requestId;
    }

    public static LedgerTransaction pending(
            TransactionType transactionType,
            UUID fromAccountId,
            UUID toAccountId,
            BigDecimal amount,
            String idempotencyKey,
            String requestId
    ) {
        return new LedgerTransaction(
                UUID.randomUUID(),
                transactionType,
                fromAccountId,
                toAccountId,
                amount,
                TransactionStatus.PENDING,
                idempotencyKey,
                Instant.now(),
                null,
                null,
                requestId
        );
    }

    public void markCompleted() {
        this.status = TransactionStatus.COMPLETED;
        this.completedAt = Instant.now();
        this.failureReason = null;
    }

    public void markFailed(String failureReason) {
        this.status = TransactionStatus.FAILED;
        this.completedAt = Instant.now();
        this.failureReason = failureReason;
    }

    public UUID id() {
        return id;
    }

    public TransactionType transactionType() {
        return transactionType;
    }

    public UUID fromAccountId() {
        return fromAccountId;
    }

    public UUID toAccountId() {
        return toAccountId;
    }

    public BigDecimal amount() {
        return amount;
    }

    public TransactionStatus status() {
        return status;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant completedAt() {
        return completedAt;
    }

    public String failureReason() {
        return failureReason;
    }

    public String requestId() {
        return requestId;
    }
}
