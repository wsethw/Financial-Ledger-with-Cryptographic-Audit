package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.infrastructure.persistence.entity.LedgerEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SpringDataLedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {
}
