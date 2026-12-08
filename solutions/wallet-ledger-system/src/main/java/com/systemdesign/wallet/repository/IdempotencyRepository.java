package com.systemdesign.wallet.repository;

import com.systemdesign.wallet.domain.model.IdempotencyRecord;

import java.util.Optional;

public interface IdempotencyRepository {

    /**
     * Atomically claims the idempotency key if absent.
     *
     * @return null if the claim succeeded, or the existing record if already present.
     */
    IdempotencyRecord tryClaim(IdempotencyRecord record);

    Optional<IdempotencyRecord> findByKey(String key);

    void markCompleted(String key, Object payload);

    void delete(String key);
}