package com.systemdesign.wallet.domain.exception;

import com.systemdesign.wallet.domain.enums.HoldStatus;

public class InvalidHoldStateException extends WalletDomainException {

    public InvalidHoldStateException(String holdId, HoldStatus currentStatus, String action) {
        super("INVALID_HOLD_STATE",
                "Cannot " + action + " hold " + holdId + " because current status is " + currentStatus);
    }
}