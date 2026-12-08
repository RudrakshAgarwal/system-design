package com.systemdesign.wallet.repository.inmemory;

import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.LedgerLine;
import com.systemdesign.wallet.repository.LedgerRepository;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryLedgerRepository implements LedgerRepository {

    private final ConcurrentHashMap<String, JournalEntry> entriesById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<LedgerLine>> linesByAccountId = new ConcurrentHashMap<>();

    @Override
    public void saveEntry(JournalEntry entry) {
        entriesById.put(entry.entryId(), entry);
        for (LedgerLine line : entry.lines()) {
            List<LedgerLine> accountLines = linesByAccountId.computeIfAbsent(
                    line.accountId(), k -> Collections.synchronizedList(new ArrayList<>()));
            synchronized (accountLines) {
                accountLines.add(line);
            }
        }
    }

    @Override
    public Optional<JournalEntry> findEntryById(String entryId) {
        return Optional.ofNullable(entriesById.get(entryId));
    }

    @Override
    public List<LedgerLine> findLinesByAccountId(String accountId) {
        List<LedgerLine> accountLines = linesByAccountId.get(accountId);
        if (accountLines == null) {
            return List.of();
        }
        synchronized (accountLines) {
            return List.copyOf(accountLines);
        }
    }

    @Override
    public List<JournalEntry> findAllEntries() {
        return List.copyOf(entriesById.values());
    }
}