package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import com.systemdesign.wallet.domain.model.SystemAccounts;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class HoldCapturePostingStrategy implements PostingStrategy {

    @Override
    public OperationType supportedOperation() {
        return OperationType.HOLD_CAPTURE;
    }

    @Override
    public List<PostingLeg> buildLegs(PostingRequest request) {
        return List.of(
                PostingLeg.debit(request.primaryAccountId(), request.amount()),
                PostingLeg.credit(SystemAccounts.SETTLEMENT_ACCOUNT_ID, request.amount())
        );
    }
}