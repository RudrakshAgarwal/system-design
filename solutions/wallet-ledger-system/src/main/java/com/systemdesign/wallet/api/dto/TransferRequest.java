package com.systemdesign.wallet.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank(message = "fromUserId must not be blank")
        String fromUserId,

        @NotBlank(message = "toUserId must not be blank")
        String toUserId,

        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be at least 0.01")
        @Digits(integer = 15, fraction = 2, message = "amount can have at most 2 decimal places")
        BigDecimal amount,

        @NotBlank(message = "idempotencyKey must not be blank")
        String idempotencyKey,

        String description
) {
}
