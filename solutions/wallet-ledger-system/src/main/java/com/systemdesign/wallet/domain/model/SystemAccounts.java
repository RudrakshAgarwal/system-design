package com.systemdesign.wallet.domain.model;

public final class SystemAccounts {

    public static final String SYSTEM_OWNER_ID = "SYSTEM";
    public static final String FUNDING_ACCOUNT_ID = "SYSTEM:FUNDING";
    public static final String PAYOUT_ACCOUNT_ID = "SYSTEM:PAYOUT";
    public static final String SETTLEMENT_ACCOUNT_ID = "SYSTEM:SETTLEMENT";

    private SystemAccounts() {
    }

    public static String availableAccountId(String userId) {
        return userId + ":AVAILABLE";
    }

    public static String holdAccountId(String userId) {
        return userId + ":HOLD";
    }
}