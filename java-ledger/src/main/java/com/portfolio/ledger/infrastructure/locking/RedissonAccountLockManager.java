package com.portfolio.ledger.infrastructure.locking;

import com.portfolio.ledger.application.ports.AccountLockManager;
import com.portfolio.ledger.domain.exception.DistributedLockAcquisitionException;
import com.portfolio.ledger.infrastructure.config.LedgerLockProperties;
import org.redisson.RedissonMultiLock;
import org.redisson.RedissonRedLock;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
@SuppressWarnings("deprecation")
public class RedissonAccountLockManager implements AccountLockManager {

    private final List<RedissonClient> redissonClients;
    private final LedgerLockProperties lockProperties;

    public RedissonAccountLockManager(List<RedissonClient> redissonClients, LedgerLockProperties lockProperties) {
        this.redissonClients = redissonClients;
        this.lockProperties = lockProperties;
    }

    @Override
    public <T> T executeWithLocks(Collection<UUID> accountIds, Supplier<T> action) {
        List<RLock> locks = accountIds.stream()
                .distinct()
                .sorted(Comparator.naturalOrder())
                .map(id -> buildAccountRedlock("lock:account:" + id))
                .map(lock -> (RLock) lock)
                .toList();

        RLock compositeLock = locks.size() == 1 ? locks.getFirst() : new RedissonMultiLock(locks.toArray(RLock[]::new));

        boolean acquired;
        try {
            acquired = compositeLock.tryLock(
                    lockProperties.getWaitTime().toMillis(),
                    lockProperties.getLeaseTime().toMillis(),
                    TimeUnit.MILLISECONDS
            );
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            throw new DistributedLockAcquisitionException("Distributed lock acquisition was interrupted.");
        }

        if (!acquired) {
            throw new DistributedLockAcquisitionException("The ledger is processing concurrent activity for this account. Retry the request shortly.");
        }

        try {
            return action.get();
        } finally {
            if (compositeLock.isHeldByCurrentThread()) {
                compositeLock.unlock();
            }
        }
    }

    private RLock buildAccountRedlock(String key) {
        if (redissonClients.size() == 1) {
            return redissonClients.getFirst().getLock(key);
        }

        RLock[] participantLocks = redissonClients.stream()
                .map(client -> client.getLock(key))
                .toArray(RLock[]::new);

        return new RedissonRedLock(participantLocks);
    }
}
