package com.systemdesign.wallet.strategy;

import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.exception.InvalidOperationException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PostingStrategyFactory {

    private final Map<OperationType, PostingStrategy> strategies = new EnumMap<>(OperationType.class);

    public PostingStrategyFactory(List<PostingStrategy> strategyList) {
        for (PostingStrategy strategy : strategyList) {
            PostingStrategy existing = strategies.put(strategy.supportedOperation(), strategy);
            if (existing != null) {
                throw new IllegalStateException(
                        "Duplicate PostingStrategy registered for " + strategy.supportedOperation());
            }
        }
    }

    public PostingStrategy getStrategy(OperationType operationType) {
        PostingStrategy strategy = strategies.get(operationType);
        if (strategy == null) {
            throw new InvalidOperationException("No PostingStrategy registered for operation: " + operationType);
        }
        return strategy;
    }

    public static PostingStrategyFactory defaultFactory() {
        return new PostingStrategyFactory(List.of(
                new DepositPostingStrategy(),
                new WithdrawPostingStrategy(),
                new TransferPostingStrategy(),
                new HoldPlacePostingStrategy(),
                new HoldCapturePostingStrategy(),
                new HoldReleasePostingStrategy()
        ));
    }
}
