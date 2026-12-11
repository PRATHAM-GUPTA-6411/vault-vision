package com.vaultvision.service;

import java.math.BigDecimal;

/** Business rules in one place, so they are easy to explain and change. */
public final class BankRules {

    /** Balance that must always remain in the account. */
    public static final BigDecimal MIN_BALANCE = new BigDecimal("500.00");
    /** Largest single deposit or withdrawal (Rs. 10 lakh). */
    public static final BigDecimal MAX_TRANSACTION = new BigDecimal("1000000.00");
    /** Largest balance an account may hold (Rs. 100 crore). */
    public static final BigDecimal MAX_BALANCE = new BigDecimal("1000000000.00");

    private BankRules() {
    }
}
