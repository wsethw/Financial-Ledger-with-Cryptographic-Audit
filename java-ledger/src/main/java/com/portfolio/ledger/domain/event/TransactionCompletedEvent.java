package com.portfolio.ledger.domain.event;

import com.portfolio.ledger.domain.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionCompletedEvent(
        UUID transactionId,
        TransactionType transactionType,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        String status,
        String idempotencyKey,
        Instant createdAt,
        Instant completedAt,
        String requestId
) {
}
