package com.systemdesign.wallet.core;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class AccountLockManager {

    private final ConcurrentHashMap<String, ReentrantLock> locksByAccountId = new ConcurrentHashMap<>();

    public <T> T executeWithLocks(Collection<String> accountIds, Supplier<T> action) {
        Objects.requireNonNull(accountIds, "accountIds are required");
        Objects.requireNonNull(action, "action is required");

        List<String> sortedIds = accountIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        if (sortedIds.isEmpty()) {
            throw new IllegalArgumentException("At least one accountId is required for locking");
        }

        List<ReentrantLock> acquiredLocks = new ArrayList<>(sortedIds.size());
        try {
            for (String accountId : sortedIds) {
                ReentrantLock lock = locksByAccountId.computeIfAbsent(accountId, k -> new ReentrantLock());
                lock.lock();
                acquiredLocks.add(lock);
            }
            return action.get();
        } finally {
            for (int i = acquiredLocks.size() - 1; i >= 0; i--) {
                acquiredLocks.get(i).unlock();
            }
        }
    }

    public void executeWithLocks(Collection<String> accountIds, Runnable action) {
        executeWithLocks(accountIds, () -> {
            action.run();
            return null;
        });
    }
}