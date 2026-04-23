package com.portfolio.ledger.domain.exception;

import java.util.UUID;

public class InsufficientFundsException extends DomainException {

    public InsufficientFundsException(UUID accountId) {
        super("Insufficient funds for account " + accountId);
    }
}
