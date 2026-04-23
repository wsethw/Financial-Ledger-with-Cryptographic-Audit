package com.portfolio.ledger.infrastructure.persistence.repository;

import com.portfolio.ledger.application.ports.AccountRepository;
import com.portfolio.ledger.domain.account.Account;
import com.portfolio.ledger.infrastructure.persistence.entity.AccountEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaAccountRepository implements AccountRepository {

    private final SpringDataAccountJpaRepository repository;

    public JpaAccountRepository(SpringDataAccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return repository.findById(id).map(AccountEntity::toDomain);
    }

    @Override
    public List<Account> findAll() {
        return repository.findAllByOrderByIdAsc().stream().map(AccountEntity::toDomain).toList();
    }

    @Override
    public Account save(Account account) {
        return repository.save(AccountEntity.fromDomain(account)).toDomain();
    }
}
