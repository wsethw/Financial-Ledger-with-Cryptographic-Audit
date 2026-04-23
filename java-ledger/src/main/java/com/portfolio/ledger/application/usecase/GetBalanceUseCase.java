package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.BalanceResponse;
import com.portfolio.ledger.application.ports.AccountRepository;
import com.portfolio.ledger.domain.account.Account;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class GetBalanceUseCase {

    private final AccountRepository accountRepository;

    public GetBalanceUseCase(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public BalanceResponse execute(UUID accountId) {
        Account account = accountRepository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
        return new BalanceResponse(account.id(), account.balance(), account.version());
    }
}
