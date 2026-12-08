package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.EntryDirection;
import com.systemdesign.wallet.domain.enums.OperationType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record LedgerLine(
        String lineId,
        String entryId,
        String accountId,
        EntryDirection direction,
        BigDecimal amount,
        BigDecimal balanceAfter,
        OperationType operationType,
        Instant createdAt
) {
    public LedgerLine {
        Objects.requireNonNull(lineId, "lineId is required");
        Objects.requireNonNull(entryId, "entryId is required");
        Objects.requireNonNull(accountId, "accountId is required");
        Objects.requireNonNull(direction, "direction is required");
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(balanceAfter, "balanceAfter is required");
        Objects.requireNonNull(operationType, "operationType is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
    }
}