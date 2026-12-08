package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.enums.EntryDirection;

import java.math.BigDecimal;
import java.util.Objects;

public record PostingLeg(
        String accountId,
        EntryDirection direction,
        BigDecimal amount
) {
    public PostingLeg {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("accountId must not be blank");
        }
        Objects.requireNonNull(direction, "direction is required");
        amount = Currency.INR.normalizePositive(amount);
    }

    public static PostingLeg debit(String accountId, BigDecimal amount) {
        return new PostingLeg(accountId, EntryDirection.DEBIT, amount);
    }

    public static PostingLeg credit(String accountId, BigDecimal amount) {
        return new PostingLeg(accountId, EntryDirection.CREDIT, amount);
    }
}