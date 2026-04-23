package com.portfolio.ledger.application.ports;

import com.portfolio.ledger.application.dto.TransactionResponse;

import java.time.Duration;
import java.util.Optional;

public interface IdempotencyStore {

    Optional<TransactionResponse> getProcessedTransfer(String idempotencyKey);

    boolean markProcessing(String idempotencyKey, Duration ttl);

    void storeProcessedTransfer(String idempotencyKey, TransactionResponse response, Duration ttl);

    void clearProcessing(String idempotencyKey);
}
