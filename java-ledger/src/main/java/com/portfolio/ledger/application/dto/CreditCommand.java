package com.portfolio.ledger.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CreditCommand(
        @NotNull UUID accountId,
        @NotNull @DecimalMin(value = "0.0001", inclusive = true) @Digits(integer = 15, fraction = 4) BigDecimal amount
) {
}
