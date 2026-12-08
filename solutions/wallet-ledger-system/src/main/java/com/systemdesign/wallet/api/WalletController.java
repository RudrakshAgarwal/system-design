package com.systemdesign.wallet.api;

import com.systemdesign.wallet.api.dto.CreateWalletRequest;
import com.systemdesign.wallet.api.dto.HoldActionRequest;
import com.systemdesign.wallet.api.dto.MoneyOperationRequest;
import com.systemdesign.wallet.api.dto.PlaceHoldRequest;
import com.systemdesign.wallet.api.dto.TransferRequest;
import com.systemdesign.wallet.domain.enums.EntryDirection;
import com.systemdesign.wallet.domain.enums.OperationType;
import com.systemdesign.wallet.domain.enums.SortOrder;
import com.systemdesign.wallet.domain.model.Hold;
import com.systemdesign.wallet.domain.model.JournalEntry;
import com.systemdesign.wallet.domain.model.StatementFilter;
import com.systemdesign.wallet.domain.model.StatementPage;
import com.systemdesign.wallet.domain.model.Wallet;
import com.systemdesign.wallet.domain.model.WalletBalance;
import com.systemdesign.wallet.facade.WalletFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Tag(name = "Wallet & Ledger API", description = "Double-entry wallet operations, holds, balances, and statements")
public class WalletController {

    private final WalletFacade walletFacade;

    @PostMapping
    @Operation(summary = "Create a new INR wallet with AVAILABLE and HOLD sub-accounts")
    public ResponseEntity<Wallet> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        Wallet wallet = walletFacade.createWallet(request.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(wallet);
    }

    @PostMapping("/{userId}/deposits")
    @Operation(summary = "Deposit funds from SYSTEM:FUNDING into user's AVAILABLE account")
    public ResponseEntity<JournalEntry> deposit(@PathVariable String userId,
                                                @Valid @RequestBody MoneyOperationRequest request) {
        JournalEntry entry = walletFacade.deposit(
                userId, request.amount(), request.idempotencyKey(), request.description());
        return ResponseEntity.ok(entry);
    }

    @PostMapping("/{userId}/withdrawals")
    @Operation(summary = "Withdraw funds from user's AVAILABLE account to SYSTEM:PAYOUT")
    public ResponseEntity<JournalEntry> withdraw(@PathVariable String userId,
                                                 @Valid @RequestBody MoneyOperationRequest request) {
        JournalEntry entry = walletFacade.withdraw(
                userId, request.amount(), request.idempotencyKey(), request.description());
        return ResponseEntity.ok(entry);
    }

    @PostMapping("/transfers")
    @Operation(summary = "Peer-to-peer transfer between two users' AVAILABLE accounts")
    public ResponseEntity<JournalEntry> transfer(@Valid @RequestBody TransferRequest request) {
        JournalEntry entry = walletFacade.transfer(
                request.fromUserId(),
                request.toUserId(),
                request.amount(),
                request.idempotencyKey(),
                request.description());
        return ResponseEntity.ok(entry);
    }

    @PostMapping("/{userId}/holds")
    @Operation(summary = "Place a hold moving funds from AVAILABLE to HOLD sub-account")
    public ResponseEntity<Hold> placeHold(@PathVariable String userId,
                                          @Valid @RequestBody PlaceHoldRequest request) {
        Hold hold = walletFacade.placeHold(
                userId, request.amount(), request.idempotencyKey(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(hold);
    }

    @PostMapping("/holds/{holdId}/capture")
    @Operation(summary = "Capture an ACTIVE hold, settling funds from HOLD to SYSTEM:SETTLEMENT")
    public ResponseEntity<JournalEntry> captureHold(@PathVariable String holdId,
                                                    @Valid @RequestBody HoldActionRequest request) {
        JournalEntry entry = walletFacade.captureHold(holdId, request.idempotencyKey());
        return ResponseEntity.ok(entry);
    }

    @PostMapping("/holds/{holdId}/release")
    @Operation(summary = "Release an ACTIVE hold, returning funds from HOLD back to AVAILABLE")
    public ResponseEntity<JournalEntry> releaseHold(@PathVariable String holdId,
                                                    @Valid @RequestBody HoldActionRequest request) {
        JournalEntry entry = walletFacade.releaseHold(holdId, request.idempotencyKey());
        return ResponseEntity.ok(entry);
    }

    @GetMapping("/{userId}/balance")
    @Operation(summary = "Get O(1) balance breakdown (available, held, total) for a user")
    public ResponseEntity<WalletBalance> getBalance(@PathVariable String userId) {
        return ResponseEntity.ok(walletFacade.getBalance(userId));
    }

    @GetMapping("/{userId}/statement")
    @Operation(summary = "Query filtered, sorted, and paginated ledger statement for a user")
    public ResponseEntity<StatementPage> getStatement(
            @PathVariable String userId,
            @RequestParam(required = false) Set<OperationType> operationTypes,
            @RequestParam(required = false) EntryDirection direction,
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "DESC") SortOrder sortOrder,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int pageSize) {

        StatementFilter filter = StatementFilter.builder()
                .operationTypes(operationTypes)
                .direction(direction)
                .fromTime(fromTime)
                .toTime(toTime)
                .minAmount(minAmount)
                .maxAmount(maxAmount)
                .sortOrder(sortOrder)
                .page(page)
                .pageSize(pageSize)
                .build();

        return ResponseEntity.ok(walletFacade.getStatement(userId, filter));
    }
}