package com.portfolio.ledger.application.dto;

import com.portfolio.ledger.domain.transaction.TransactionStatus;
import com.portfolio.ledger.domain.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID transactionId,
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
}
