package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.application.ports.LedgerTransactionRepository;
import com.portfolio.ledger.domain.transaction.LedgerTransaction;
import com.portfolio.ledger.infrastructure.persistence.entity.LedgerTransactionEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaLedgerTransactionRepository implements LedgerTransactionRepository {

    private final SpringDataLedgerTransactionJpaRepository repository;

    public JpaLedgerTransactionRepository(SpringDataLedgerTransactionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<LedgerTransaction> findByIdempotencyKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(LedgerTransactionEntity::toDomain);
    }

    @Override
    public List<LedgerTransaction> findRecent(int limit) {
        return repository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit))
                .stream()
                .map(LedgerTransactionEntity::toDomain)
                .toList();
    }

    @Override
    public LedgerTransaction save(LedgerTransaction transaction) {
        return repository.save(LedgerTransactionEntity.fromDomain(transaction)).toDomain();
    }
}
