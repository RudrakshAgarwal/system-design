package com.systemdesign.wallet.service;

import com.systemdesign.wallet.domain.enums.SortOrder;
import com.systemdesign.wallet.domain.exception.WalletNotFoundException;
import com.systemdesign.wallet.domain.model.Account;
import com.systemdesign.wallet.domain.model.LedgerLine;
import com.systemdesign.wallet.domain.model.StatementFilter;
import com.systemdesign.wallet.domain.model.StatementPage;
import com.systemdesign.wallet.domain.model.Wallet;
import com.systemdesign.wallet.domain.model.WalletBalance;
import com.systemdesign.wallet.repository.AccountRepository;
import com.systemdesign.wallet.repository.LedgerRepository;
import com.systemdesign.wallet.repository.WalletRepository;
import com.systemdesign.wallet.specification.LedgerFilterSpec;
import com.systemdesign.wallet.specification.LedgerFilterSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatementQueryService {

    private final WalletRepository walletRepository;
    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;

    public WalletBalance getBalance(String userId) {
        Wallet wallet = getRequiredWallet(userId);
        Account availableAccount = getRequiredAccount(wallet.getAvailableAccountId());
        Account holdAccount = getRequiredAccount(wallet.getHoldAccountId());

        return WalletBalance.of(
                wallet.getUserId(),
                availableAccount.getBalance(),
                holdAccount.getBalance()
        );
    }

    public StatementPage getStatement(String userId, StatementFilter filter) {
        Wallet wallet = getRequiredWallet(userId);
        StatementFilter effectiveFilter = (filter != null) ? filter : StatementFilter.defaultFilter();
        effectiveFilter.validate();

        List<LedgerLine> allUserLines = new ArrayList<>();
        allUserLines.addAll(ledgerRepository.findLinesByAccountId(wallet.getAvailableAccountId()));
        allUserLines.addAll(ledgerRepository.findLinesByAccountId(wallet.getHoldAccountId()));

        LedgerFilterSpec spec = LedgerFilterSpecs.fromFilter(effectiveFilter);

        Comparator<LedgerLine> comparator = Comparator.comparing(LedgerLine::createdAt)
                .thenComparing(LedgerLine::lineId);
        if (effectiveFilter.getSortOrder() == SortOrder.DESC) {
            comparator = comparator.reversed();
        }

        List<LedgerLine> filtered = allUserLines.stream()
                .filter(spec::matches)
                .sorted(comparator)
                .toList();

        int page = effectiveFilter.getPage();
        int pageSize = effectiveFilter.getPageSize();
        long totalElements = filtered.size();
        int totalPages = (totalElements == 0) ? 0 : (int) Math.ceil((double) totalElements / pageSize);

        long startOffset = (long) page * pageSize;
        if (startOffset >= filtered.size()) {
            return new StatementPage(List.of(), page, pageSize, totalElements, totalPages);
        }

        int fromIndex = (int) startOffset;
        int toIndex = Math.min(fromIndex + pageSize, filtered.size());

        return new StatementPage(
                filtered.subList(fromIndex, toIndex),
                page,
                pageSize,
                totalElements,
                totalPages
        );
    }

    private Wallet getRequiredWallet(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));
    }

    private Account getRequiredAccount(String accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new WalletNotFoundException(accountId));
    }
}