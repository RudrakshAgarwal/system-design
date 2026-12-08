package com.systemdesign.wallet.domain.exception;

public class InvalidAmountException extends WalletDomainException {

    public InvalidAmountException(String message) {
        super("INVALID_AMOUNT", message);
    }
}