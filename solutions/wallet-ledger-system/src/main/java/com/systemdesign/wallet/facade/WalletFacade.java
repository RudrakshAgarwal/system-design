package com.systemdesign.wallet.facade;

import com.systemdesign.wallet.domain.model.Hold;
import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.StatementFilter;
import com.systemdesign.wallet.domain.model.StatementPage;
import com.systemdesign.wallet.domain.model.Wallet;
import com.systemdesign.wallet.domain.model.WalletBalance;
import com.systemdesign.wallet.service.HoldService;
import com.systemdesign.wallet.service.StatementQueryService;
import com.systemdesign.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class WalletFacade {

    private final WalletService walletService;
    private final HoldService holdService;
    private final StatementQueryService statementQueryService;

    public Wallet createWallet(String userId) {
        return walletService.createWallet(userId);
    }

    public JournalEntry deposit(String userId, BigDecimal amount, String idempotencyKey, String description) {
        return walletService.deposit(userId, amount, idempotencyKey, description);
    }

    public JournalEntry withdraw(String userId, BigDecimal amount, String idempotencyKey, String description) {
        return walletService.withdraw(userId, amount, idempotencyKey, description);
    }

    public JournalEntry transfer(String fromUserId,
                                 String toUserId,
                                 BigDecimal amount,
                                 String idempotencyKey,
                                 String description) {
        return walletService.transfer(fromUserId, toUserId, amount, idempotencyKey, description);
    }

    public Hold placeHold(String userId, BigDecimal amount, String idempotencyKey, String description) {
        return holdService.placeHold(userId, amount, idempotencyKey, description);
    }

    public JournalEntry captureHold(String holdId, String idempotencyKey) {
        return holdService.captureHold(holdId, idempotencyKey);
    }

    public JournalEntry releaseHold(String holdId, String idempotencyKey) {
        return holdService.releaseHold(holdId, idempotencyKey);
    }

    public WalletBalance getBalance(String userId) {
        return statementQueryService.getBalance(userId);
    }

    public StatementPage getStatement(String userId, StatementFilter filter) {
        return statementQueryService.getStatement(userId, filter);
    }
}