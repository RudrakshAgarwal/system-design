package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.EntryDirection;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.enums.SortOrder;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

@Getter
@Builder
public class StatementFilter {

    private final Set<OperationType> operationTypes;
    private final EntryDirection direction;
    private final Instant fromTime;
    private final Instant toTime;
    private final BigDecimal minAmount;
    private final BigDecimal maxAmount;

    @Builder.Default
    private final SortOrder sortOrder = SortOrder.DESC;

    @Builder.Default
    private final int page = 0;

    @Builder.Default
    private final int pageSize = 20;

    public static StatementFilter defaultFilter() {
        return StatementFilter.builder().build();
    }

    public void validate() {
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (pageSize < 1 || pageSize > 200) {
            throw new IllegalArgumentException("pageSize must be between 1 and 200");
        }
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new IllegalArgumentException("fromTime must not be after toTime");
        }
        if (minAmount != null && minAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("minAmount must not be negative");
        }
        if (maxAmount != null && maxAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("maxAmount must not be negative");
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new IllegalArgumentException("minAmount must not exceed maxAmount");
        }
    }
}
