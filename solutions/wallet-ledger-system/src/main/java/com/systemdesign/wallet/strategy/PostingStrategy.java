package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;

import java.util.List;

public interface PostingStrategy {

    OperationType supportedOperation();

    List<PostingLeg> buildLegs(PostingRequest request);
}