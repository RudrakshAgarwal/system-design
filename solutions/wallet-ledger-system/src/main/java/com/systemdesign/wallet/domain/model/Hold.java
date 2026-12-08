package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.enums.HoldStatus;
import com.systemdesign.wallet.domain.exception.InvalidHoldStateException;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Getter
public class Hold {

    private final String holdId;
    private final String userId;
    private final BigDecimal amount;
    private volatile HoldStatus status;
    private final String placeEntryId;
    private volatile String settlementEntryId;
    private final Instant createdAt;
    private volatile Instant updatedAt;

    public Hold(String holdId,
                String userId,
                BigDecimal amount,
                String placeEntryId,
                Instant createdAt) {
        this.holdId = Objects.requireNonNull(holdId, "holdId is required");
        this.userId = Objects.requireNonNull(userId, "userId is required");
        this.amount = Currency.INR.normalizePositive(amount);
        this.status = HoldStatus.ACTIVE;
        this.placeEntryId = Objects.requireNonNull(placeEntryId, "placeEntryId is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.updatedAt = createdAt;
    }

    public boolean isActive() {
        return this.status == HoldStatus.ACTIVE;
    }

    public void markCaptured(String settlementEntryId, Instant updatedAt) {
        if (this.status != HoldStatus.ACTIVE) {
            throw new InvalidHoldStateException(holdId, this.status, "capture");
        }
        this.status = HoldStatus.CAPTURED;
        this.settlementEntryId = Objects.requireNonNull(settlementEntryId, "settlementEntryId is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
    }

    public void markReleased(String settlementEntryId, Instant updatedAt) {
        if (this.status != HoldStatus.ACTIVE) {
            throw new InvalidHoldStateException(holdId, this.status, "release");
        }
        this.status = HoldStatus.RELEASED;
        this.settlementEntryId = Objects.requireNonNull(settlementEntryId, "settlementEntryId is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
    }
}