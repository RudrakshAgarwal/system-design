package com.systemdesign.wallet.specification;

import com.systemdesign.wallet.domain.enums.EntryDirection;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.StatementFilter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

public final class LedgerFilterSpecs {

    private LedgerFilterSpecs() {
    }

    public static LedgerFilterSpec matchAll() {
        return line -> true;
    }

    public static LedgerFilterSpec byOperationTypes(Set<OperationType> types) {
        return line -> types.contains(line.operationType());
    }

    public static LedgerFilterSpec byDirection(EntryDirection direction) {
        return line -> line.direction() == direction;
    }

    public static LedgerFilterSpec createdAtOrAfter(Instant fromTime) {
        return line -> !line.createdAt().isBefore(fromTime);
    }

    public static LedgerFilterSpec createdAtOrBefore(Instant toTime) {
        return line -> !line.createdAt().isAfter(toTime);
    }

    public static LedgerFilterSpec minAmount(BigDecimal minAmount) {
        return line -> line.amount().compareTo(minAmount) >= 0;
    }

    public static LedgerFilterSpec maxAmount(BigDecimal maxAmount) {
        return line -> line.amount().compareTo(maxAmount) <= 0;
    }

    public static LedgerFilterSpec fromFilter(StatementFilter filter) {
        LedgerFilterSpec spec = matchAll();

        if (filter.getOperationTypes() != null && !filter.getOperationTypes().isEmpty()) {
            spec = spec.and(byOperationTypes(filter.getOperationTypes()));
        }
        if (filter.getDirection() != null) {
            spec = spec.and(byDirection(filter.getDirection()));
        }
        if (filter.getFromTime() != null) {
            spec = spec.and(createdAtOrAfter(filter.getFromTime()));
        }
        if (filter.getToTime() != null) {
            spec = spec.and(createdAtOrBefore(filter.getToTime()));
        }
        if (filter.getMinAmount() != null) {
            spec = spec.and(minAmount(filter.getMinAmount()));
        }
        if (filter.getMaxAmount() != null) {
            spec = spec.and(maxAmount(filter.getMaxAmount()));
        }

        return spec;
    }
}