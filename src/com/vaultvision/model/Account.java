package com.vaultvision.model;

import java.math.BigDecimal;

/** A bank account with its personal details already decrypted. */
public final class Account {

    public static final String STATUS_ACTIVE = "ACTIVE";

    private final long accountNumber;
    private final String name;
    private final String address;
    private final String phone;
    private final String email;
    private final String aadhaar;
    private final String status;
    private final BigDecimal balance;
    private final int failedAttempts;
    private final long lockedUntilMillis;
    private final String pinHash;
    private final String pinSalt;

    public Account(long accountNumber, String name, String address, String phone, String email, String aadhaar,
                   String status, BigDecimal balance, int failedAttempts, long lockedUntilMillis,
                   String pinHash, String pinSalt) {
        this.accountNumber = accountNumber;
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.email = email;
        this.aadhaar = aadhaar;
        this.status = status;
        this.balance = balance;
        this.failedAttempts = failedAttempts;
        this.lockedUntilMillis = lockedUntilMillis;
        this.pinHash = pinHash;
        this.pinSalt = pinSalt;
    }

    public long getAccountNumber() { return accountNumber; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getAadhaar() { return aadhaar; }
    public String getStatus() { return status; }
    public BigDecimal getBalance() { return balance; }
    public int getFailedAttempts() { return failedAttempts; }
    public long getLockedUntilMillis() { return lockedUntilMillis; }
    public String getPinHash() { return pinHash; }
    public String getPinSalt() { return pinSalt; }

    public boolean isActive() { return STATUS_ACTIVE.equals(status); }

    public boolean isLocked(long nowMillis) { return lockedUntilMillis > nowMillis; }

    /** Aadhaar shown as XXXX XXXX 1234 so the full number never appears on screen. */
    public String getMaskedAadhaar() {
        return "XXXX XXXX " + aadhaar.substring(aadhaar.length() - 4);
    }
}
