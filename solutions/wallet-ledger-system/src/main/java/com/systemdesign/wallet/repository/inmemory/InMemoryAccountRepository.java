package com.systemdesign.wallet.repository.inmemory;

import com.systemdesign.wallet.domain.model.Account;
import com.systemdesign.wallet.repository.AccountRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryAccountRepository implements AccountRepository {

    private final ConcurrentHashMap<String, Account> accountsById = new ConcurrentHashMap<>();

    @Override
    public void save(Account account) {
        accountsById.put(account.getAccountId(), account);
    }

    @Override
    public boolean saveIfAbsent(Account account) {
        return accountsById.putIfAbsent(account.getAccountId(), account) == null;
    }

    @Override
    public Optional<Account> findById(String accountId) {
        return Optional.ofNullable(accountsById.get(accountId));
    }

    @Override
    public List<Account> findAll() {
        return List.copyOf(accountsById.values());
    }
}
