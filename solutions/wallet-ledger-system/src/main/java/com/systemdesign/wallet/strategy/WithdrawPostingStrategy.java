package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import com.systemdesign.wallet.domain.model.SystemAccounts;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class WithdrawPostingStrategy implements PostingStrategy {

    @Override
    public OperationType supportedOperation() {
        return OperationType.WITHDRAW;
    }

    @Override
    public List<PostingLeg> buildLegs(PostingRequest request) {
        return List.of(
                PostingLeg.debit(request.primaryAccountId(), request.amount()),
                PostingLeg.credit(SystemAccounts.PAYOUT_ACCOUNT_ID, request.amount())
        );
    }
}