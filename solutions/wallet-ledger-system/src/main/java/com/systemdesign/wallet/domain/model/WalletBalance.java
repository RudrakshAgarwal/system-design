package com.systemdesign.wallet.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record WalletBalance(
        String userId,
        BigDecimal availableBalance,
        BigDecimal heldBalance,
        BigDecimal totalBalance
) {
    public WalletBalance {
        Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(availableBalance, "availableBalance is required");
        Objects.requireNonNull(heldBalance, "heldBalance is required");
        Objects.requireNonNull(totalBalance, "totalBalance is required");
    }

    public static WalletBalance of(String userId, BigDecimal availableBalance, BigDecimal heldBalance) {
        return new WalletBalance(
                userId,
                availableBalance,
                heldBalance,
                availableBalance.add(heldBalance)
        );
    }
}