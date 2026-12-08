package com.systemdesign.wallet.repository;

import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.LedgerLine;

import java.util.List;
import java.util.Optional;

public interface LedgerRepository {

    void saveEntry(JournalEntry entry);

    Optional<JournalEntry> findEntryById(String entryId);

    List<LedgerLine> findLinesByAccountId(String accountId);

    List<JournalEntry> findAllEntries();
}
