package com.portfolio.ledger.application.ports;

import com.portfolio.ledger.domain.transaction.LedgerTransaction;

import java.util.List;
import java.util.Optional;

public interface LedgerTransactionRepository {

    Optional<LedgerTransaction> findByIdempotencyKey(String idempotencyKey);

    List<LedgerTransaction> findRecent(int limit);

    LedgerTransaction save(LedgerTransaction transaction);
}
