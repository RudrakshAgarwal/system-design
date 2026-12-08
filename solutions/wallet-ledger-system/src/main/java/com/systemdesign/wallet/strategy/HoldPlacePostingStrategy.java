package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class HoldPlacePostingStrategy implements PostingStrategy {

    @Override
    public OperationType supportedOperation() {
        return OperationType.HOLD_PLACE;
    }

    @Override
    public List<PostingLeg> buildLegs(PostingRequest request) {
        String holdAccountId = Objects.requireNonNull(
                request.secondaryAccountId(), "Hold sub-accountId is required to place a hold");
        return List.of(
                PostingLeg.debit(request.primaryAccountId(), request.amount()),
                PostingLeg.credit(holdAccountId, request.amount())
        );
    }
}