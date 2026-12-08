package com.systemdesign.wallet.domain.exception;

public class HoldNotFoundException extends WalletDomainException {

    public HoldNotFoundException(String holdId) {
        super("HOLD_NOT_FOUND", "Hold not found: " + holdId);
    }
}