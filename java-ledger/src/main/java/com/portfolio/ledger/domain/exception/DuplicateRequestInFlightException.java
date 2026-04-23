package com.portfolio.ledger.domain.exception;

public class DuplicateRequestInFlightException extends DomainException {

    public DuplicateRequestInFlightException(String idempotencyKey) {
        super("Idempotency key is already being processed: " + idempotencyKey);
    }
}
