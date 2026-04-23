package com.portfolio.ledger.infrastructure.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.ports.IdempotencyStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class RedisIdempotencyStore implements IdempotencyStore {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisIdempotencyStore(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<TransactionResponse> getProcessedTransfer(String idempotencyKey) {
        String payload = redisTemplate.opsForValue().get(responseKey(idempotencyKey));
        if (payload == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(objectMapper.readValue(payload, TransactionResponse.class));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not read cached idempotent response.", exception);
        }
    }

    @Override
    public boolean markProcessing(String idempotencyKey, Duration ttl) {
        Boolean stored = redisTemplate.opsForValue().setIfAbsent(processingKey(idempotencyKey), "PROCESSING", ttl);
        return Boolean.TRUE.equals(stored);
    }

    @Override
    public void storeProcessedTransfer(String idempotencyKey, TransactionResponse response, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(responseKey(idempotencyKey), objectMapper.writeValueAsString(response), ttl);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not cache idempotent transfer response.", exception);
        }
    }

    @Override
    public void clearProcessing(String idempotencyKey) {
        redisTemplate.delete(processingKey(idempotencyKey));
    }

    private String responseKey(String idempotencyKey) {
        return "ledger:idempotency:transfer:response:" + idempotencyKey;
    }

    private String processingKey(String idempotencyKey) {
        return "ledger:idempotency:transfer:processing:" + idempotencyKey;
    }
}
