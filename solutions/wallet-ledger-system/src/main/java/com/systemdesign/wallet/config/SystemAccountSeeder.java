package com.systemdesign.wallet.config;

import com.systemdesign.wallet.domain.enums.AccountType;
import com.systemdesign.wallet.domain.enums.Currency;
import com.systemdesign.wallet.domain.model.Account;
import com.systemdesign.wallet.domain.model.SystemAccounts;
import com.systemdesign.wallet.repository.AccountRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SystemAccountSeeder {

    private final AccountRepository accountRepository;

    @PostConstruct
    public void seed() {
        Instant now = Instant.now();
        List<Account> systemAccounts = List.of(
                new Account(
                        SystemAccounts.FUNDING_ACCOUNT_ID,
                        SystemAccounts.SYSTEM_OWNER_ID,
                        AccountType.SYSTEM_FUNDING,
                        Currency.INR,
                        true,
                        now),
                new Account(
                        SystemAccounts.PAYOUT_ACCOUNT_ID,
                        SystemAccounts.SYSTEM_OWNER_ID,
                        AccountType.SYSTEM_PAYOUT,
                        Currency.INR,
                        true,
                        now),
                new Account(
                        SystemAccounts.SETTLEMENT_ACCOUNT_ID,
                        SystemAccounts.SYSTEM_OWNER_ID,
                        AccountType.SYSTEM_SETTLEMENT,
                        Currency.INR,
                        true,
                        now)
        );

        for (Account account : systemAccounts) {
            if (accountRepository.saveIfAbsent(account)) {
                log.info("Seeded system account: {}", account.getAccountId());
            }
        }
    }
}
