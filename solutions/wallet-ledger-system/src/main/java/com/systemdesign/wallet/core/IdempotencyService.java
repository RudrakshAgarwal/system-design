package com.systemdesign.wallet.core;

import com.systemdesign.wallet.domain.enums.IdempotencyStatus;
import com.systemdesign.wallet.domain.exception.ConcurrentRequestException;
import com.systemdesign.wallet.domain.exception.IdempotencyConflictException;
import com.systemdesign.wallet.domain.model.IdempotencyRecord;
import com.systemdesign.wallet.repository.IdempotencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRepository idempotencyRepository;

    @SuppressWarnings("unchecked")
    public <T> T execute(String idempotencyKey, String requestFingerprint, Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
        if (requestFingerprint == null || requestFingerprint.isBlank()) {
            throw new IllegalArgumentException("requestFingerprint must not be blank");
        }
        Objects.requireNonNull(action, "action is required");

        IdempotencyRecord claimed = IdempotencyRecord.inProgress(idempotencyKey, requestFingerprint);
        IdempotencyRecord existing = idempotencyRepository.tryClaim(claimed);

        if (existing != null) {
            if (!existing.requestFingerprint().equals(requestFingerprint)) {
                log.warn("Idempotency conflict detected for key={}", idempotencyKey);
                throw new IdempotencyConflictException(idempotencyKey);
            }
            if (existing.status() == IdempotencyStatus.COMPLETED) {
                log.info("Returning cached idempotent response for key={}", idempotencyKey);
                return (T) existing.responsePayload();
            }
            log.warn("Concurrent duplicate request in progress for key={}", idempotencyKey);
            throw new ConcurrentRequestException(idempotencyKey);
        }

        try {
            T result = action.get();
            idempotencyRepository.markCompleted(idempotencyKey, result);
            return result;
        } catch (RuntimeException | Error ex) {
            idempotencyRepository.delete(idempotencyKey);
            throw ex;
        }
    }
}