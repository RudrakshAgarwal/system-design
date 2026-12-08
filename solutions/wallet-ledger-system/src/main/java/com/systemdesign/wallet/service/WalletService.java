package com.systemdesign.wallet.service;

import com.systemdesign.wallet.core.IdempotencyService;
import com.systemdesign.wallet.core.LedgerEngine;
import com.systemdesign.wallet.domain.enums.AccountStatus;
import com.systemdesign.wallet.domain.enums.AccountType;
import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.exception.InvalidOperationException;
import com.systemdesign.wallet.domain.exception.WalletAlreadyExistsException;
import com.systemdesign.wallet.domain.exception.WalletNotFoundException;
import com.systemdesign.wallet.domain.model.*;
import com.systemdesign.wallet.repository.AccountRepository;
import com.systemdesign.wallet.repository.WalletRepository;
import com.systemdesign.wallet.strategy.PostingStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final AccountRepository accountRepository;
    private final IdempotencyService idempotencyService;
    private final PostingStrategyFactory strategyFactory;
    private final LedgerEngine ledgerEngine;

    public Wallet createWallet(String userId) {
        validateNonBlank(userId, "userId");
        String trimmedUserId = userId.trim();

        Instant now = Instant.now();
        String availableAccountId = SystemAccounts.availableAccountId(trimmedUserId);
        String holdAccountId = SystemAccounts.holdAccountId(trimmedUserId);

        Account availableAccount = new Account(
                availableAccountId, trimmedUserId, AccountType.USER_AVAILABLE, Currency.INR, false, now);
        Account holdAccount = new Account(
                holdAccountId, trimmedUserId, AccountType.USER_HOLD, Currency.INR, false, now);

        accountRepository.saveIfAbsent(availableAccount);
        accountRepository.saveIfAbsent(holdAccount);

        Wallet wallet = new Wallet(
                "WAL-" + UUID.randomUUID(),
                trimmedUserId,
                availableAccountId,
                holdAccountId,
                AccountStatus.ACTIVE,
                now
        );

        if (!walletRepository.saveIfAbsent(wallet)) {
            throw new WalletAlreadyExistsException(trimmedUserId);
        }

        log.info("Created walletId={} for userId={}", wallet.getWalletId(), trimmedUserId);
        return wallet;
    }

    public JournalEntry deposit(String userId, BigDecimal amount, String idempotencyKey, String description) {
        validateNonBlank(userId, "userId");
        BigDecimal normalizedAmount = Currency.INR.normalizePositive(amount);
        String fingerprint = "DEPOSIT|" + userId + "|" + normalizedAmount.toPlainString();

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Wallet wallet = getRequiredWallet(userId);
            PostingRequest request = PostingRequest.singleAccount(wallet.getAvailableAccountId(), normalizedAmount);
            List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.DEPOSIT).buildLegs(request);
            return ledgerEngine.post(idempotencyKey, OperationType.DEPOSIT, wallet.getWalletId(), description, legs);
        });
    }

    public JournalEntry withdraw(String userId, BigDecimal amount, String idempotencyKey, String description) {
        validateNonBlank(userId, "userId");
        BigDecimal normalizedAmount = Currency.INR.normalizePositive(amount);
        String fingerprint = "WITHDRAW|" + userId + "|" + normalizedAmount.toPlainString();

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Wallet wallet = getRequiredWallet(userId);
            PostingRequest request = PostingRequest.singleAccount(wallet.getAvailableAccountId(), normalizedAmount);
            List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.WITHDRAW).buildLegs(request);
            return ledgerEngine.post(idempotencyKey, OperationType.WITHDRAW, wallet.getWalletId(), description, legs);
        });
    }

    public JournalEntry transfer(String fromUserId,
                                 String toUserId,
                                 BigDecimal amount,
                                 String idempotencyKey,
                                 String description) {
        validateNonBlank(fromUserId, "fromUserId");
        validateNonBlank(toUserId, "toUserId");
        if (fromUserId.equals(toUserId)) {
            throw new InvalidOperationException("Cannot transfer funds to the same user: " + fromUserId);
        }

        BigDecimal normalizedAmount = Currency.INR.normalizePositive(amount);
        String fingerprint = "TRANSFER|" + fromUserId + "|" + toUserId + "|" + normalizedAmount.toPlainString();

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Wallet fromWallet = getRequiredWallet(fromUserId);
            Wallet toWallet = getRequiredWallet(toUserId);

            PostingRequest request = PostingRequest.dualAccount(
                    fromWallet.getAvailableAccountId(), toWallet.getAvailableAccountId(), normalizedAmount);
            List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.TRANSFER).buildLegs(request);
            String referenceId = fromWallet.getWalletId() + "->" + toWallet.getWalletId();

            return ledgerEngine.post(idempotencyKey, OperationType.TRANSFER, referenceId, description, legs);
        });
    }

    private Wallet getRequiredWallet(String userId) {
        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));
    }

    private void validateNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
    }
}
