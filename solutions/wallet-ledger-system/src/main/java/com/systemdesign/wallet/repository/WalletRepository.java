package com.systemdesign.wallet.repository;

import com.systemdesign.wallet.domain.model.Wallet;

import java.util.Optional;

public interface WalletRepository {

    boolean saveIfAbsent(Wallet wallet);

    void save(Wallet wallet);

    Optional<Wallet> findByUserId(String userId);

    boolean existsByUserId(String userId);
}
