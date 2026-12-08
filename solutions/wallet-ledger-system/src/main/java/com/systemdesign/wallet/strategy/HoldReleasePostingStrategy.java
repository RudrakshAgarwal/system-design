package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class HoldReleasePostingStrategy implements PostingStrategy {

    @Override
    public OperationType supportedOperation() {
        return OperationType.HOLD_RELEASE;
    }

    @Override
    public List<PostingLeg> buildLegs(PostingRequest request) {
        String availableAccountId = Objects.requireNonNull(
                request.secondaryAccountId(), "Available sub-accountId is required to release a hold");
        return List.of(
                PostingLeg.debit(request.primaryAccountId(), request.amount()),
                PostingLeg.credit(availableAccountId, request.amount())
        );
    }
}