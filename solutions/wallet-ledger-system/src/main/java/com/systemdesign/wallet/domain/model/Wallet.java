package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.AccountStatus;
import lombok.Getter;

import java.time.Instant;
import java.util.Objects;

@Getter
public class Wallet {

    private final String walletId;
    private final String userId;
    private final String availableAccountId;
    private final String holdAccountId;
    private volatile AccountStatus status;
    private final Instant createdAt;

    public Wallet(String walletId,
                  String userId,
                  String availableAccountId,
                  String holdAccountId,
                  AccountStatus status,
                  Instant createdAt) {
        this.walletId = Objects.requireNonNull(walletId, "walletId is required");
        this.userId = Objects.requireNonNull(userId, "userId is required");
        this.availableAccountId = Objects.requireNonNull(availableAccountId, "availableAccountId is required");
        this.holdAccountId = Objects.requireNonNull(holdAccountId, "holdAccountId is required");
        this.status = Objects.requireNonNull(status, "status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public boolean isActive() {
        return this.status == AccountStatus.ACTIVE;
    }

    public void freeze() {
        this.status = AccountStatus.FROZEN;
    }

    public void activate() {
        this.status = AccountStatus.ACTIVE;
    }
}