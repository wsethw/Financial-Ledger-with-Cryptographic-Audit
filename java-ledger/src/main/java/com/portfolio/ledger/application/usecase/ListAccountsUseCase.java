package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.BalanceResponse;
import com.portfolio.ledger.application.ports.AccountRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ListAccountsUseCase {

    private final AccountRepository accountRepository;

    public ListAccountsUseCase(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public List<BalanceResponse> execute() {
        return accountRepository.findAll()
                .stream()
                .map(account -> new BalanceResponse(account.id(), account.balance(), account.version()))
                .toList();
    }
}
