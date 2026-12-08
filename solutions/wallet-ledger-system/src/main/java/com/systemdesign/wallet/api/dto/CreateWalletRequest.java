package com.systemdesign.wallet.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateWalletRequest(
        @NotBlank(message = "userId must not be blank")
        String userId
) {
}
