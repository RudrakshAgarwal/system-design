package com.systemdesign.wallet.repository.inmemory;

import com.systemdesign.wallet.domain.model.IdempotencyRecord;
import com.systemdesign.wallet.repository.IdempotencyRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryIdempotencyRepository implements IdempotencyRepository {

    private final ConcurrentHashMap<String, IdempotencyRecord> recordsByKey = new ConcurrentHashMap<>();

    @Override
    public IdempotencyRecord tryClaim(IdempotencyRecord record) {
        return recordsByKey.putIfAbsent(record.idempotencyKey(), record);
    }

    @Override
    public Optional<IdempotencyRecord> findByKey(String key) {
        return Optional.ofNullable(recordsByKey.get(key));
    }

    @Override
    public void markCompleted(String key, Object payload) {
        recordsByKey.computeIfPresent(key, (k, existing) -> existing.completed(payload));
    }

    @Override
    public void delete(String key) {
        recordsByKey.remove(key);
    }
}
