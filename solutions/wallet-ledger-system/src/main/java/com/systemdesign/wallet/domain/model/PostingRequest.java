package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.Currency;

import java.math.BigDecimal;

public record PostingRequest(
        String primaryAccountId,
        String secondaryAccountId,
        BigDecimal amount
) {
    public PostingRequest {
        if (primaryAccountId == null || primaryAccountId.isBlank()) {
            throw new IllegalArgumentException("primaryAccountId must not be blank");
        }
        amount = Currency.INR.normalizePositive(amount);
    }

    public static PostingRequest singleAccount(String primaryAccountId, BigDecimal amount) {
        return new PostingRequest(primaryAccountId, null, amount);
    }

    public static PostingRequest dualAccount(String primaryAccountId, String secondaryAccountId, BigDecimal amount) {
        if (secondaryAccountId == null || secondaryAccountId.isBlank()) {
            throw new IllegalArgumentException("secondaryAccountId must not be blank");
        }
        return new PostingRequest(primaryAccountId, secondaryAccountId, amount);
    }
}
