package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.infrastructure.persistence.entity.LedgerTransactionEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataLedgerTransactionJpaRepository extends JpaRepository<LedgerTransactionEntity, UUID> {

    Optional<LedgerTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    List<LedgerTransactionEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
