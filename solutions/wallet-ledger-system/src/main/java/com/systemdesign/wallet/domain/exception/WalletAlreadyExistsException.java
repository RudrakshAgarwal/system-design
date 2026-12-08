package com.systemdesign.wallet.domain.exception;

public class WalletAlreadyExistsException extends WalletDomainException {

    public WalletAlreadyExistsException(String userId) {
        super("WALLET_ALREADY_EXISTS", "Wallet already exists for user: " + userId);
    }
}
