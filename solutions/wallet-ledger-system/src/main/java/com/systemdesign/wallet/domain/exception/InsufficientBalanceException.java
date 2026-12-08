package com.systemdesign.wallet.domain.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends WalletDomainException {

    public InsufficientBalanceException(String accountId, BigDecimal available, BigDecimal requested) {
        super("INSUFFICIENT_BALANCE",
                "Insufficient balance in account " + accountId
                        + ": available=" + available + ", requested=" + requested);
    }
}