package com.portfolio.ledger.application.ports;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Supplier;

public interface AccountLockManager {

    <T> T executeWithLocks(Collection<UUID> accountIds, Supplier<T> action);
}
