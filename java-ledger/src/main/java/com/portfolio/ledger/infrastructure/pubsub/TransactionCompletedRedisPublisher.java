package com.portfolio.ledger.infrastructure.pubsub;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ledger.domain.event.TransactionCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TransactionCompletedRedisPublisher {

    public static final String CHANNEL = "ledger:transaction:completed";
    private static final Logger log = LoggerFactory.getLogger(TransactionCompletedRedisPublisher.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public TransactionCompletedRedisPublisher(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransactionCompleted(TransactionCompletedEvent event) {
        try {
            redisTemplate.convertAndSend(CHANNEL, objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException exception) {
            log.error("Could not serialize transaction completed event {} for Redis publication.", event.transactionId(), exception);
        } catch (Exception exception) {
            log.error("Could not publish transaction completed event {} to Redis channel {}.", event.transactionId(), CHANNEL, exception);
        }
    }
}
