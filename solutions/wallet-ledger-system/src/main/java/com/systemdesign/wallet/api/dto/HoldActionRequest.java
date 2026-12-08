package com.systemdesign.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;

public record HoldActionRequest(
        @NotBlank(message = "idempotencyKey must not be blank")
        String idempotencyKey
) {
}