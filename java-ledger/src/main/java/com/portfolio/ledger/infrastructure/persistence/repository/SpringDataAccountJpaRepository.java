package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.infrastructure.persistence.entity.AccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SpringDataAccountJpaRepository extends JpaRepository<AccountEntity, UUID> {

    java.util.List<AccountEntity> findAllByOrderByIdAsc();
}
