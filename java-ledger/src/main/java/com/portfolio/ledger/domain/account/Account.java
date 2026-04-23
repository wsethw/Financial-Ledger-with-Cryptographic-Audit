package com.portfolio.ledger.domain.account;

import com.portfolio.ledger.domain.common.MoneyRules;
import com.portfolio.ledger.domain.exception.InvalidAmountException;
import com.portfolio.ledger.domain.exception.InsufficientFundsException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

public class Account {

    private final UUID id;
    private BigDecimal balance;
    private final long version;

    public Account(UUID id, BigDecimal balance, long version) {
        this.id = Objects.requireNonNull(id, "id is required");
        if (balance == null) {
            throw new InvalidAmountException("Balance is required.");
        }
        BigDecimal normalizedBalance = balance.setScale(4, RoundingMode.HALF_EVEN);
        if (normalizedBalance.signum() < 0) {
            throw new InvalidAmountException("Balance cannot be negative.");
        }
        this.balance = normalizedBalance;
        this.version = version;
    }

    public UUID id() {
        return id;
    }

    public BigDecimal balance() {
        return balance;
    }

    public long version() {
        return version;
    }

    public void credit(BigDecimal amount) {
        BigDecimal normalized = MoneyRules.normalize(amount);
        balance = balance.add(normalized);
    }

    public void debit(BigDecimal amount) {
        BigDecimal normalized = MoneyRules.normalize(amount);
        if (balance.compareTo(normalized) < 0) {
            throw new InsufficientFundsException(id);
        }
        balance = balance.subtract(normalized);
    }
}
