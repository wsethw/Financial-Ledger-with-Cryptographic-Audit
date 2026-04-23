package com.portfolio.ledger.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferCommand(
        @NotNull UUID fromAccountId,
        @NotNull UUID toAccountId,
        @NotNull @DecimalMin(value = "0.0001", inclusive = true) @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @NotBlank @Size(max = 128) String idempotencyKey
) {
}
