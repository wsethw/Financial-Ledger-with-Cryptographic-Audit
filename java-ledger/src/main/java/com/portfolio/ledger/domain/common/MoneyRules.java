package com.portfolio.ledger.domain.common;

import com.portfolio.ledger.domain.exception.InvalidAmountException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyRules {

    private static final int SCALE = 4;

    private MoneyRules() {
    }

    public static BigDecimal normalize(BigDecimal amount) {
        if (amount == null) {
            throw new InvalidAmountException("Amount is required.");
        }
        BigDecimal normalized = amount.setScale(SCALE, RoundingMode.HALF_EVEN);
        if (normalized.signum() <= 0) {
            throw new InvalidAmountException("Amount must be greater than zero.");
        }
        return normalized;
    }
}
