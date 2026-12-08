package com.systemdesign.wallet;

import com.systemdesign.wallet.config.SystemAccountSeeder;
import com.systemdesign.wallet.core.AccountLockManager;
import com.systemdesign.wallet.core.IdempotencyService;
import com.systemdesign.wallet.core.LedgerEngine;
import com.systemdesign.wallet.domain.enums.HoldStatus;
import com.systemdesign.wallet.domain.exception.ConcurrentRequestException;
import com.systemdesign.wallet.domain.exception.IdempotencyConflictException;
import com.systemdesign.wallet.domain.exception.InsufficientBalanceException;
import com.systemdesign.wallet.domain.exception.InvalidHoldStateException;
import com.systemdesign.wallet.domain.model.Account;
import com.systemdesign.wallet.domain.model.Hold;
import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.WalletBalance;
import com.systemdesign.wallet.facade.WalletFacade;
import com.systemdesign.wallet.repository.inmemory.InMemoryAccountRepository;
import com.systemdesign.wallet.repository.inmemory.InMemoryHoldRepository;
import com.systemdesign.wallet.repository.inmemory.InMemoryIdempotencyRepository;
import com.systemdesign.wallet.repository.inmemory.InMemoryLedgerRepository;
import com.systemdesign.wallet.repository.inmemory.InMemoryWalletRepository;
import com.systemdesign.wallet.service.HoldService;
import com.systemdesign.wallet.service.StatementQueryService;
import com.systemdesign.wallet.service.WalletService;
import com.systemdesign.wallet.strategy.PostingStrategyFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletLedgerConcurrencyTest {

    private InMemoryAccountRepository accountRepository;
    private InMemoryHoldRepository holdRepository;
    private InMemoryLedgerRepository ledgerRepository;
    private WalletFacade walletFacade;

    @BeforeEach
    void setUp() {
        InMemoryWalletRepository walletRepository = new InMemoryWalletRepository();
        accountRepository = new InMemoryAccountRepository();
        ledgerRepository = new InMemoryLedgerRepository();
        holdRepository = new InMemoryHoldRepository();
        InMemoryIdempotencyRepository idempotencyRepository = new InMemoryIdempotencyRepository();

        new SystemAccountSeeder(accountRepository).seed();

        AccountLockManager lockManager = new AccountLockManager();
        IdempotencyService idempotencyService = new IdempotencyService(idempotencyRepository);
        LedgerEngine ledgerEngine = new LedgerEngine(accountRepository, ledgerRepository, lockManager);
        PostingStrategyFactory strategyFactory = PostingStrategyFactory.defaultFactory();

        WalletService walletService = new WalletService(
                walletRepository, accountRepository, idempotencyService, strategyFactory, ledgerEngine);
        HoldService holdService = new HoldService(
                walletRepository, holdRepository, idempotencyService, lockManager, strategyFactory, ledgerEngine);
        StatementQueryService queryService = new StatementQueryService(
                walletRepository, accountRepository, ledgerRepository);

        walletFacade = new WalletFacade(walletService, holdService, queryService);
    }

    @Test
    void bidirectionalTransfers_shouldNeverDeadlockAndPreserveMoneyConservation() throws InterruptedException {
        walletFacade.createWallet("alice");
        walletFacade.createWallet("bob");
        walletFacade.deposit("alice", new BigDecimal("10000.00"), "seed-alice", "Initial funding");
        walletFacade.deposit("bob", new BigDecimal("10000.00"), "seed-bob", "Initial funding");

        int totalTransfers = 200;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalTransfers);
        Queue<Throwable> unexpectedErrors = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < totalTransfers; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    if (index % 2 == 0) {
                        walletFacade.transfer("alice", "bob", new BigDecimal("10.00"), "tx-" + index, "A->B");
                    } else {
                        walletFacade.transfer("bob", "alice", new BigDecimal("10.00"), "tx-" + index, "B->A");
                    }
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completedWithoutDeadlock = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdownNow();

        assertTrue(completedWithoutDeadlock, "Deadlock detected during opposite-direction transfers");
        assertTrue(unexpectedErrors.isEmpty(), "Unexpected errors: " + unexpectedErrors);

        WalletBalance alice = walletFacade.getBalance("alice");
        WalletBalance bob = walletFacade.getBalance("bob");

        assertEquals(0, new BigDecimal("10000.00").compareTo(alice.availableBalance()));
        assertEquals(0, new BigDecimal("10000.00").compareTo(bob.availableBalance()));
        assertGlobalZeroSumInvariant();
    }

    @Test
    void concurrentWithdrawals_shouldPreventOverdraftAndDoubleDebits() throws InterruptedException {
        walletFacade.createWallet("alice");
        walletFacade.deposit("alice", new BigDecimal("1000.00"), "seed-1", "Initial deposit");

        int threads = 50;
        ExecutorService executor = Executors.newFixedThreadPool(20);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger insufficientCount = new AtomicInteger();
        Queue<Throwable> unexpectedErrors = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < threads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    walletFacade.withdraw("alice", new BigDecimal("100.00"), "wd-" + index, "Concurrent withdraw");
                    successCount.incrementAndGet();
                } catch (InsufficientBalanceException ex) {
                    insufficientCount.incrementAndGet();
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS));
        executor.shutdownNow();

        assertTrue(unexpectedErrors.isEmpty(), "Unexpected errors: " + unexpectedErrors);
        assertEquals(10, successCount.get(), "Exactly 10 withdrawals of 100 should succeed from 1000");
        assertEquals(40, insufficientCount.get(), "Remaining 40 withdrawals must fail with InsufficientBalanceException");
        assertEquals(0, new BigDecimal("0.00").compareTo(walletFacade.getBalance("alice").availableBalance()));
        assertGlobalZeroSumInvariant();
    }

    @Test
    void concurrentDuplicateIdempotencyKey_shouldPostExactlyOnceAndRejectPayloadMismatch() throws InterruptedException {
        walletFacade.createWallet("alice");

        int threads = 30;
        String sharedKey = "idem-deposit-999";
        ExecutorService executor = Executors.newFixedThreadPool(15);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        Set<String> returnedEntryIds = ConcurrentHashMap.newKeySet();
        AtomicInteger inProgressConflicts = new AtomicInteger();
        Queue<Throwable> unexpectedErrors = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    JournalEntry entry = walletFacade.deposit(
                            "alice", new BigDecimal("500.00"), sharedKey, "UPI Deposit");
                    returnedEntryIds.add(entry.entryId());
                } catch (ConcurrentRequestException ex) {
                    inProgressConflicts.incrementAndGet();
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS));
        executor.shutdownNow();

        assertTrue(unexpectedErrors.isEmpty(), "Unexpected errors: " + unexpectedErrors);
        assertEquals(1, returnedEntryIds.size(), "All successful calls must return the exact same JournalEntry");
        assertEquals(1, ledgerRepository.findAllEntries().size(), "Ledger must contain exactly 1 JournalEntry");
        assertEquals(0, new BigDecimal("500.00").compareTo(walletFacade.getBalance("alice").availableBalance()));

        // Post-completion retry with same key and same payload returns identical JournalEntry
        JournalEntry replay = walletFacade.deposit("alice", new BigDecimal("500.00"), sharedKey, "UPI Deposit");
        assertTrue(returnedEntryIds.contains(replay.entryId()));

        // Reuse of same key with a different amount must throw IdempotencyConflictException
        assertThrows(IdempotencyConflictException.class, () ->
                walletFacade.deposit("alice", new BigDecimal("750.00"), sharedKey, "Tampered retry"));

        assertGlobalZeroSumInvariant();
    }

    @Test
    void concurrentCaptureVsRelease_shouldAllowExactlyOneHoldTransition() throws InterruptedException {
        walletFacade.createWallet("alice");
        walletFacade.deposit("alice", new BigDecimal("1000.00"), "seed-hold", "Funding");
        Hold hold = walletFacade.placeHold("alice", new BigDecimal("400.00"), "hold-1", "Order margin block");

        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger captureWins = new AtomicInteger();
        AtomicInteger releaseWins = new AtomicInteger();
        AtomicInteger invalidStateCount = new AtomicInteger();
        Queue<Throwable> unexpectedErrors = new ConcurrentLinkedQueue<>();

        for (int i = 0; i < threads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    if (index % 2 == 0) {
                        walletFacade.captureHold(hold.getHoldId(), "cap-key-" + index);
                        captureWins.incrementAndGet();
                    } else {
                        walletFacade.releaseHold(hold.getHoldId(), "rel-key-" + index);
                        releaseWins.incrementAndGet();
                    }
                } catch (InvalidHoldStateException ex) {
                    invalidStateCount.incrementAndGet();
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS));
        executor.shutdownNow();

        assertTrue(unexpectedErrors.isEmpty(), "Unexpected errors: " + unexpectedErrors);
        assertEquals(1, captureWins.get() + releaseWins.get(), "Exactly one transition must succeed");
        assertEquals(threads - 1, invalidStateCount.get(), "All losing threads must see InvalidHoldStateException");

        Hold updatedHold = holdRepository.findById(hold.getHoldId()).orElseThrow();
        WalletBalance balance = walletFacade.getBalance("alice");

        assertEquals(0, new BigDecimal("0.00").compareTo(balance.heldBalance()));
        if (captureWins.get() == 1) {
            assertEquals(HoldStatus.CAPTURED, updatedHold.getStatus());
            assertEquals(0, new BigDecimal("600.00").compareTo(balance.availableBalance()));
        } else {
            assertEquals(HoldStatus.RELEASED, updatedHold.getStatus());
            assertEquals(0, new BigDecimal("1000.00").compareTo(balance.availableBalance()));
        }

        assertGlobalZeroSumInvariant();
    }

    private void assertGlobalZeroSumInvariant() {
        List<Account> allAccounts = accountRepository.findAll();
        BigDecimal netSystemBalance = allAccounts.stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(0, BigDecimal.ZERO.compareTo(netSystemBalance),
                "Double-entry global zero-sum violated! Net sum across all accounts = " + netSystemBalance);
    }
}