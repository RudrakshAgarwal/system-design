package com.systemdesign.wallet.repository.inmemory;

import com.systemdesign.wallet.domain.model.Wallet;
import com.systemdesign.wallet.repository.WalletRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryWalletRepository implements WalletRepository {

    private final ConcurrentHashMap<String, Wallet> walletsByUserId = new ConcurrentHashMap<>();

    @Override
    public boolean saveIfAbsent(Wallet wallet) {
        return walletsByUserId.putIfAbsent(wallet.getUserId(), wallet) == null;
    }

    @Override
    public void save(Wallet wallet) {
        walletsByUserId.put(wallet.getUserId(), wallet);
    }

    @Override
    public Optional<Wallet> findByUserId(String userId) {
        return Optional.ofNullable(walletsByUserId.get(userId));
    }

    @Override
    public boolean existsByUserId(String userId) {
        return walletsByUserId.containsKey(userId);
    }
}
