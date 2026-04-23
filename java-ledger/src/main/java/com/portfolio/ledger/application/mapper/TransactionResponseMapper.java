package com.portfolio.ledger.application.mapper;

import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.domain.transaction.LedgerTransaction;

public final class TransactionResponseMapper {

    private TransactionResponseMapper() {
    }

    public static TransactionResponse toResponse(LedgerTransaction transaction) {
        return new TransactionResponse(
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
}
