package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.IdempotencyStatus;

import java.time.Instant;
import java.util.Objects;

public record IdempotencyRecord(
        String idempotencyKey,
        String requestFingerprint,
        IdempotencyStatus status,
        Object responsePayload,
        Instant createdAt
) {
    public IdempotencyRecord {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
        if (requestFingerprint == null || requestFingerprint.isBlank()) {
            throw new IllegalArgumentException("requestFingerprint must not be blank");
        }
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public static IdempotencyRecord inProgress(String key, String fingerprint) {
        return new IdempotencyRecord(key, fingerprint, IdempotencyStatus.IN_PROGRESS, null, Instant.now());
    }

    public IdempotencyRecord completed(Object payload) {
        return new IdempotencyRecord(idempotencyKey, requestFingerprint, IdempotencyStatus.COMPLETED, payload, createdAt);
    }

    public IdempotencyRecord failed() {
        return new IdempotencyRecord(idempotencyKey, requestFingerprint, IdempotencyStatus.FAILED, null, createdAt);
    }
}
