package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.application.ports.LedgerEntryRepository;
import com.portfolio.ledger.domain.entry.LedgerEntry;
import com.portfolio.ledger.infrastructure.persistence.entity.LedgerEntryEntity;
import org.springframework.stereotype.Repository;

import java.util.Collection;

@Repository
public class JpaLedgerEntryRepository implements LedgerEntryRepository {

    private final SpringDataLedgerEntryJpaRepository repository;

    public JpaLedgerEntryRepository(SpringDataLedgerEntryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void saveAll(Collection<LedgerEntry> entries) {
        repository.saveAll(entries.stream().map(LedgerEntryEntity::fromDomain).toList());
    }
}
