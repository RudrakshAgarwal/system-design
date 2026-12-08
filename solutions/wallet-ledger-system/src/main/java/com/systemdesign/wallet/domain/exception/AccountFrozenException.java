package com.systemdesign.wallet.domain.exception;

public class AccountFrozenException extends WalletDomainException {

    public AccountFrozenException(String accountId) {
        super("ACCOUNT_FROZEN", "Account is frozen and cannot process transactions: " + accountId);
    }
}
