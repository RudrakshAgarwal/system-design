package com.systemdesign.wallet.repository;

import com.systemdesign.wallet.domain.model.Account;

import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    void save(Account account);

    boolean saveIfAbsent(Account account);

    Optional<Account> findById(String accountId);

    List<Account> findAll();
}
