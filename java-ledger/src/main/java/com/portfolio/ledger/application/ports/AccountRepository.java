package com.portfolio.ledger.application.ports;

import com.portfolio.ledger.domain.account.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository {

    Optional<Account> findById(UUID id);

    List<Account> findAll();

    Account save(Account account);
}
