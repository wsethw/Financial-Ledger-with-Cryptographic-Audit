package com.portfolio.ledger.domain.exception;

public class DistributedLockAcquisitionException extends DomainException {

    public DistributedLockAcquisitionException(String message) {
        super(message);
    }
}
