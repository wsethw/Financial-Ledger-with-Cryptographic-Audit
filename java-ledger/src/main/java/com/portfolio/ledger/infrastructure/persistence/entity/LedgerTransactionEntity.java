package com.portfolio.ledger.infrastructure.persistence.entity;

import com.portfolio.ledger.domain.transaction.LedgerTransaction;
import com.portfolio.ledger.domain.transaction.TransactionStatus;
import com.portfolio.ledger.domain.transaction.TransactionType;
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
@Table(name = "transactions", schema = "ledger")
public class LedgerTransactionEntity {

    @Id
    @Column(nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 16)
    private TransactionType transactionType;

    @Column(name = "from_account_id")
    private UUID fromAccountId;

    @Column(name = "to_account_id")
    private UUID toAccountId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TransactionStatus status;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "request_id", length = 64)
    private String requestId;

    protected LedgerTransactionEntity() {
    }

    public LedgerTransactionEntity(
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
        this.id = id;
        this.transactionType = transactionType;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
        this.failureReason = failureReason;
        this.requestId = requestId;
    }

    public static LedgerTransactionEntity fromDomain(LedgerTransaction transaction) {
        return new LedgerTransactionEntity(
                transaction.id(),
                transaction.transactionType(),
                transaction.fromAccountId(),
                transaction.toAccountId(),
                transaction.amount(),
                transaction.status(),
                transaction.idempotencyKey(),
                transaction.createdAt(),
                transaction.completedAt(),
                transaction.failureReason(),
                transaction.requestId()
        );
    }

    public LedgerTransaction toDomain() {
        return new LedgerTransaction(id, transactionType, fromAccountId, toAccountId, amount, status, idempotencyKey, createdAt, completedAt, failureReason, requestId);
    }
}
