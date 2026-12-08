package com.systemdesign.wallet.domain.model;

import com.systemdesign.wallet.domain.enums.AccountStatus;
import com.systemdesign.wallet.domain.enums.AccountType;
import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.exception.AccountFrozenException;
import com.systemdesign.wallet.domain.exception.InsufficientBalanceException;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Getter
public class Account {

    private final String accountId;
    private final String ownerId;
    private final AccountType accountType;
    private final Currency currency;
    private volatile BigDecimal balance;
    private volatile AccountStatus status;
    private final boolean allowNegative;
    private final Instant createdAt;

    public Account(String accountId,
                   String ownerId,
                   AccountType accountType,
                   Currency currency,
                   boolean allowNegative,
                   Instant createdAt) {
        this.accountId = Objects.requireNonNull(accountId, "accountId is required");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId is required");
        this.accountType = Objects.requireNonNull(accountType, "accountType is required");
        this.currency = Objects.requireNonNull(currency, "currency is required");
        this.balance = currency.zero();
        this.status = AccountStatus.ACTIVE;
        this.allowNegative = allowNegative;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public boolean isActive() {
        return this.status == AccountStatus.ACTIVE;
    }

    public boolean canDebit(BigDecimal amount) {
        BigDecimal normalized = currency.normalizePositive(amount);
        return allowNegative || this.balance.compareTo(normalized) >= 0;
    }

    public void applyDebit(BigDecimal amount) {
        if (!isActive()) {
            throw new AccountFrozenException(accountId);
        }
        BigDecimal normalized = currency.normalizePositive(amount);
        if (!canDebit(normalized)) {
            throw new InsufficientBalanceException(accountId, this.balance, normalized);
        }
        this.balance = this.balance.subtract(normalized);
    }

    public void applyCredit(BigDecimal amount) {
        if (!isActive()) {
            throw new AccountFrozenException(accountId);
        }
        BigDecimal normalized = currency.normalizePositive(amount);
        this.balance = this.balance.add(normalized);
    }

    public void freeze() {
        this.status = AccountStatus.FROZEN;
    }

    public void activate() {
        this.status = AccountStatus.ACTIVE;
    }
}
