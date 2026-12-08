package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class TransferPostingStrategy implements PostingStrategy {

    @Override
    public OperationType supportedOperation() {
        return OperationType.TRANSFER;
    }

    @Override
    public List<PostingLeg> buildLegs(PostingRequest request) {
        String destinationAccountId = Objects.requireNonNull(
                request.secondaryAccountId(), "Destination accountId is required for transfer");
        return List.of(
                PostingLeg.debit(request.primaryAccountId(), request.amount()),
                PostingLeg.credit(destinationAccountId, request.amount())
        );
    }
}