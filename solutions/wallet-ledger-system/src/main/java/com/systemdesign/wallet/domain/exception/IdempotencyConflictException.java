package com.systemdesign.wallet.domain.exception;

public class IdempotencyConflictException extends WalletDomainException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("IDEMPOTENCY_CONFLICT",
                "Idempotency key '" + idempotencyKey + "' was already used with different request parameters");
    }
}