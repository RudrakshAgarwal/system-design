package com.systemdesign.wallet.domain.exception;

import java.math.BigDecimal;

public class UnbalancedJournalException extends WalletDomainException {

    public UnbalancedJournalException(BigDecimal totalDebits, BigDecimal totalCredits) {
        super("UNBALANCED_JOURNAL",
                "Double-entry invariant violated: totalDebits=" + totalDebits
                        + ", totalCredits=" + totalCredits);
    }
}