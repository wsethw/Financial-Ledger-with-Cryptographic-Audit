package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.mapper.TransactionResponseMapper;
import com.portfolio.ledger.application.ports.LedgerTransactionRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ListTransactionsUseCase {

    private final LedgerTransactionRepository ledgerTransactionRepository;

    public ListTransactionsUseCase(LedgerTransactionRepository ledgerTransactionRepository) {
        this.ledgerTransactionRepository = ledgerTransactionRepository;
    }

    public List<TransactionResponse> execute(int limit) {
        int normalizedLimit = Math.clamp(limit, 1, 100);
        return ledgerTransactionRepository.findRecent(normalizedLimit)
                .stream()
                .map(TransactionResponseMapper::toResponse)
                .toList();
    }
}
