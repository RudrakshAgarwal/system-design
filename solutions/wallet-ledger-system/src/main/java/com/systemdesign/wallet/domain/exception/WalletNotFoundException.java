package com.systemdesign.wallet.domain.exception;

public class WalletNotFoundException extends WalletDomainException {

    public WalletNotFoundException(String identifier) {
        super("WALLET_NOT_FOUND", "Wallet or account not found: " + identifier);
    }
}