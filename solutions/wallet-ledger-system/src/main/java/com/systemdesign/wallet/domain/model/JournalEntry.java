package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.OperationType;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record JournalEntry(
        String entryId,
        String idempotencyKey,
        OperationType operationType,
        String referenceId,
        String description,
        List<LedgerLine> lines,
        Instant createdAt
) {
    public JournalEntry {
        Objects.requireNonNull(entryId, "entryId is required");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey is required");
        Objects.requireNonNull(operationType, "operationType is required");
        Objects.requireNonNull(lines, "lines are required");
        if (lines.size() < 2) {
            throw new IllegalArgumentException("Double-entry journal must have at least 2 ledger lines");
        }
        lines = List.copyOf(lines);
        Objects.requireNonNull(createdAt, "createdAt is required");
    }
}
