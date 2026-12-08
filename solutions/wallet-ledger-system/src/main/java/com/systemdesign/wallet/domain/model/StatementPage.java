package com.systemdesign.wallet.domain.model;

import java.util.List;
import java.util.Objects;

public record StatementPage(
        List<LedgerLine> lines,
        int page,
        int pageSize,
        long totalElements,
        int totalPages
) {
    public StatementPage {
        Objects.requireNonNull(lines, "lines are required");
        lines = List.copyOf(lines);
    }
}