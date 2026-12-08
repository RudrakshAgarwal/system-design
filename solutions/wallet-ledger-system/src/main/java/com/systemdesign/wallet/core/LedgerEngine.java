package com.systemdesign.wallet.core;

import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.enums.EntryDirection;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.exception.*;
import com.systemdesign.wallet.domain.model.Account;
import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.LedgerLine;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.repository.AccountRepository;
import com.systemdesign.wallet.repository.LedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerEngine {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final AccountLockManager lockManager;

    public JournalEntry post(String idempotencyKey,
                             OperationType operationType,
                             String referenceId,
                             String description,
                             List<PostingLeg> legs) {
        Objects.requireNonNull(operationType, "operationType is required");
        if (legs == null || legs.size() < 2) {
            throw new InvalidOperationException("A double-entry journal requires at least 2 posting legs");
        }

        validateZeroSum(legs);

        List<String> accountIds = legs.stream()
                .map(PostingLeg::accountId)
                .toList();

        return lockManager.executeWithLocks(accountIds, () -> {
            // Phase 1: Load and validate EVERY account before mutating ANY balance (all-or-nothing)
            Map<String, Account> accountsById = new HashMap<>();
            Map<String, BigDecimal> projectedBalances = new HashMap<>();

            for (PostingLeg leg : legs) {
                Account account = accountsById.computeIfAbsent(
                        leg.accountId(),
                        id -> accountRepository.findById(id)
                                .orElseThrow(() -> new WalletNotFoundException(id)));

                if (!account.isActive()) {
                    throw new AccountFrozenException(account.getAccountId());
                }

                BigDecimal currentProjected = projectedBalances.getOrDefault(
                        account.getAccountId(), account.getBalance());
                BigDecimal nextProjected = (leg.direction() == EntryDirection.DEBIT)
                        ? currentProjected.subtract(leg.amount())
                        : currentProjected.add(leg.amount());

                if (!account.isAllowNegative() && nextProjected.compareTo(BigDecimal.ZERO) < 0) {
                    throw new InsufficientBalanceException(
                            account.getAccountId(), currentProjected, leg.amount());
                }
                projectedBalances.put(account.getAccountId(), nextProjected);
            }

            // Phase 2: Apply mutations and build immutable ledger lines
            String entryId = "JE-" + UUID.randomUUID();
            Instant now = Instant.now();
            List<LedgerLine> ledgerLines = new ArrayList<>(legs.size());

            for (PostingLeg leg : legs) {
                Account account = accountsById.get(leg.accountId());
                if (leg.direction() == EntryDirection.DEBIT) {
                    account.applyDebit(leg.amount());
                } else {
                    account.applyCredit(leg.amount());
                }
                accountRepository.save(account);

                ledgerLines.add(new LedgerLine(
                        "LL-" + UUID.randomUUID(),
                        entryId,
                        account.getAccountId(),
                        leg.direction(),
                        leg.amount(),
                        account.getBalance(),
                        operationType,
                        now
                ));
            }

            // Phase 3: Append immutable journal entry
            JournalEntry entry = new JournalEntry(
                    entryId,
                    idempotencyKey,
                    operationType,
                    referenceId,
                    description,
                    ledgerLines,
                    now
            );
            ledgerRepository.saveEntry(entry);

            log.info("Posted JournalEntry id={}, opType={}, legs={}", entryId, operationType, legs.size());
            return entry;
        });
    }

    private void validateZeroSum(List<PostingLeg> legs) {
        BigDecimal totalDebits = Currency.INR.zero();
        BigDecimal totalCredits = Currency.INR.zero();

        for (PostingLeg leg : legs) {
            if (leg.direction() == EntryDirection.DEBIT) {
                totalDebits = totalDebits.add(leg.amount());
            } else {
                totalCredits = totalCredits.add(leg.amount());
            }
        }

        if (totalDebits.compareTo(totalCredits) != 0) {
            throw new UnbalancedJournalException(totalDebits, totalCredits);
        }
    }
}