package com.portfolio.ledger.application.usecase;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class OptimisticConcurrencyExecutor {

    private static final Logger log = LoggerFactory.getLogger(OptimisticConcurrencyExecutor.class);

    private final int maxRetries;

    public OptimisticConcurrencyExecutor(@Value("${ledger.concurrency.max-retries:12}") int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public <T> T execute(String operationName, AttemptAwareAction<T> action) {
        int attempt = 1;

        while (true) {
            try {
                return action.execute(attempt);
            } catch (ObjectOptimisticLockingFailureException exception) {
                if (attempt >= maxRetries) {
                    log.error("Optimistic locking exhausted for operation {} after {} attempts.", operationName, attempt, exception);
                    throw exception;
                }

                log.warn("Optimistic locking conflict on operation {}. Retrying attempt {}/{}.", operationName, attempt + 1, maxRetries);
                backoff(attempt);
                attempt++;
            }
        }
    }

    private void backoff(int attempt) {
        try {
            long baseMillis = Math.min(25L * attempt, 250L);
            long jitterMillis = ThreadLocalRandom.current().nextLong(20L, 90L);
            Thread.sleep(baseMillis + jitterMillis);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Retry interrupted.", interruptedException);
        }
    }

    @FunctionalInterface
    public interface AttemptAwareAction<T> {
        T execute(int attempt);
    }
}
