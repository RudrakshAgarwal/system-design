package com.systemdesign.wallet.specification;

import com.systemdesign.wallet.domain.model.LedgerLine;

import java.util.Objects;

@FunctionalInterface
public interface LedgerFilterSpec {

    boolean matches(LedgerLine line);

    default LedgerFilterSpec and(LedgerFilterSpec other) {
        Objects.requireNonNull(other, "other specification is required");
        return line -> this.matches(line) && other.matches(line);
    }
}