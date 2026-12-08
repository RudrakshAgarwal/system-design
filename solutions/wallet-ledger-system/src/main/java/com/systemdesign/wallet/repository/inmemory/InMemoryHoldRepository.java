package com.systemdesign.wallet.repository.inmemory;

import com.systemdesign.wallet.domain.model.Hold;
import com.systemdesign.wallet.repository.HoldRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryHoldRepository implements HoldRepository {

    private final ConcurrentHashMap<String, Hold> holdsById = new ConcurrentHashMap<>();

    @Override
    public void save(Hold hold) {
        holdsById.put(hold.getHoldId(), hold);
    }

    @Override
    public Optional<Hold> findById(String holdId) {
        return Optional.ofNullable(holdsById.get(holdId));
    }

    @Override
    public List<Hold> findByUserId(String userId) {
        return holdsById.values().stream()
                .filter(hold -> hold.getUserId().equals(userId))
                .toList();
    }
}
