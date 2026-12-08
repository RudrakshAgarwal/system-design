package com.systemdesign.wallet.repository;

import com.systemdesign.wallet.domain.model.Hold;

import java.util.List;
import java.util.Optional;

public interface HoldRepository {

    void save(Hold hold);

    Optional<Hold> findById(String holdId);

    List<Hold> findByUserId(String userId);
}
