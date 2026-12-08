package com.systemdesign.wallet.domain.exception;

public class InvalidOperationException extends WalletDomainException {

    public InvalidOperationException(String message) {
        super("INVALID_OPERATION", message);
    }
}
