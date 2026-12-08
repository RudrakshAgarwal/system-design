package com.systemdesign.wallet.domain.enums;

import com.systemdesign.wallet.domain.exception.InvalidAmountException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@RequiredArgsConstructor
public enum Currency {
    INR(2);

    private final int scale;

    public BigDecimal zero() {
        return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
    }

    public BigDecimal normalizePositive(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Amount must be strictly greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > scale) {
            throw new InvalidAmountException(
                    "Amount cannot have more than " + scale + " decimal places for " + name());
        }
        return amount.setScale(scale, RoundingMode.HALF_UP);
    }

    public BigDecimal normalizeNonNegative(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAmountException("Amount must be zero or positive");
        }
        if (amount.stripTrailingZeros().scale() > scale) {
            throw new InvalidAmountException(
                    "Amount cannot have more than " + scale + " decimal places for " + name());
        }
        return amount.setScale(scale, RoundingMode.HALF_UP);
    }
}
