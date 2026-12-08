package com.systemdesign.wallet.service;

import com.systemdesign.wallet.core.AccountLockManager;
import com.systemdesign.wallet.core.IdempotencyService;
import com.systemdesign.wallet.core.LedgerEngine;
import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.exception.HoldNotFoundException;
import com.systemdesign.wallet.domain.exception.InvalidHoldStateException;
import com.systemdesign.wallet.domain.exception.WalletNotFoundException;
import com.systemdesign.wallet.domain.model.Hold;
import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.PostingLeg;
import com.systemdesign.wallet.domain.model.PostingRequest;
import com.systemdesign.wallet.domain.model.SystemAccounts;
import com.systemdesign.wallet.domain.model.Wallet;
import com.systemdesign.wallet.repository.HoldRepository;
import com.systemdesign.wallet.repository.WalletRepository;
import com.systemdesign.wallet.strategy.PostingStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class HoldService {

    private final WalletRepository walletRepository;
    private final HoldRepository holdRepository;
    private final IdempotencyService idempotencyService;
    private final AccountLockManager lockManager;
    private final PostingStrategyFactory strategyFactory;
    private final LedgerEngine ledgerEngine;

    public Hold placeHold(String userId, BigDecimal amount, String idempotencyKey, String description) {
        validateNonBlank(userId, "userId");
        BigDecimal normalizedAmount = Currency.INR.normalizePositive(amount);
        String fingerprint = "HOLD_PLACE|" + userId + "|" + normalizedAmount.toPlainString();

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Wallet wallet = getRequiredWallet(userId);
            String holdId = "HLD-" + UUID.randomUUID();

            PostingRequest request = PostingRequest.dualAccount(
                    wallet.getAvailableAccountId(), wallet.getHoldAccountId(), normalizedAmount);
            List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.HOLD_PLACE).buildLegs(request);

            JournalEntry entry = ledgerEngine.post(
                    idempotencyKey, OperationType.HOLD_PLACE, holdId, description, legs);

            Hold hold = new Hold(holdId, userId, normalizedAmount, entry.entryId(), entry.createdAt());
            holdRepository.save(hold);

            log.info("Placed holdId={} for userId={}, amount={}", holdId, userId, normalizedAmount);
            return hold;
        });
    }

    public JournalEntry captureHold(String holdId, String idempotencyKey) {
        validateNonBlank(holdId, "holdId");
        String fingerprint = "HOLD_CAPTURE|" + holdId;

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Hold hold = getRequiredHold(holdId);
            Wallet wallet = getRequiredWallet(hold.getUserId());

            List<String> lockAccounts = List.of(
                    wallet.getHoldAccountId(), SystemAccounts.SETTLEMENT_ACCOUNT_ID);

            return lockManager.executeWithLocks(lockAccounts, () -> {
                if (!hold.isActive()) {
                    throw new InvalidHoldStateException(holdId, hold.getStatus(), "capture");
                }

                PostingRequest request = PostingRequest.singleAccount(
                        wallet.getHoldAccountId(), hold.getAmount());
                List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.HOLD_CAPTURE).buildLegs(request);

                JournalEntry entry = ledgerEngine.post(
                        idempotencyKey,
                        OperationType.HOLD_CAPTURE,
                        holdId,
                        "Capture hold " + holdId,
                        legs);

                hold.markCaptured(entry.entryId(), entry.createdAt());
                holdRepository.save(hold);

                log.info("Captured holdId={} for userId={}, amount={}",
                        holdId, hold.getUserId(), hold.getAmount());
                return entry;
            });
        });
    }

    public JournalEntry releaseHold(String holdId, String idempotencyKey) {
        validateNonBlank(holdId, "holdId");
        String fingerprint = "HOLD_RELEASE|" + holdId;

        return idempotencyService.execute(idempotencyKey, fingerprint, () -> {
            Hold hold = getRequiredHold(holdId);
            Wallet wallet = getRequiredWallet(hold.getUserId());

            List<String> lockAccounts = List.of(
                    wallet.getHoldAccountId(), wallet.getAvailableAccountId());

            return lockManager.executeWithLocks(lockAccounts, () -> {
                if (!hold.isActive()) {
                    throw new InvalidHoldStateException(holdId, hold.getStatus(), "release");
                }

                PostingRequest request = PostingRequest.dualAccount(
                        wallet.getHoldAccountId(), wallet.getAvailableAccountId(), hold.getAmount());
                List<PostingLeg> legs = strategyFactory.getStrategy(OperationType.HOLD_RELEASE).buildLegs(request);

                JournalEntry entry = ledgerEngine.post(
                        idempotencyKey,
                        OperationType.HOLD_RELEASE,
                        holdId,
                        "Release hold " + holdId,
                        legs);

                hold.markReleased(entry.entryId(), entry.createdAt());
                holdRepository.save(hold);

                log.info("Released holdId={} for userId={}, amount={}",
                        holdId, hold.getUserId(), hold.getAmount());
                return entry;
            });
        });
    }

    private Hold getRequiredHold(String holdId) {
        return holdRepository.findById(holdId)
                .orElseThrow(() -> new HoldNotFoundException(holdId));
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
