package com.systemdesign.wallet.domain.exception;

import lombok.Getter;

@Getter
public abstract class WalletDomainException extends RuntimeException {

    private final String errorCode;

    protected WalletDomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
