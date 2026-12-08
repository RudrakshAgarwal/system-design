package com.systemdesign.wallet.domain.exception;

public class ConcurrentRequestException extends WalletDomainException {

    public ConcurrentRequestException(String idempotencyKey) {
        super("CONCURRENT_REQUEST",
                "A request with idempotency key '" + idempotencyKey + "' is currently in progress. Please retry.");
    }
}