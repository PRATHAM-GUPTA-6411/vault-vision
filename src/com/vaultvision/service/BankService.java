package com.vaultvision.service;

import com.vaultvision.db.AccountRepository;
import com.vaultvision.db.AccountRepository.Field;
import com.vaultvision.model.Account;
import com.vaultvision.security.Crypto;
import com.vaultvision.util.Money;
import com.vaultvision.util.Validator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Business logic: validation, PIN checks with lockout, and money movement.
 * The UI only talks to this class; it never touches SQL directly.
 */
public final class BankService {

    private final AccountRepository accounts;
    private final int maxPinAttempts;
    private final long lockoutMillis;
    private final LongSupplier clock;

    public BankService(AccountRepository accounts, int maxPinAttempts, int lockoutMinutes) {
        this(accounts, maxPinAttempts, lockoutMinutes, System::currentTimeMillis);
    }

    BankService(AccountRepository accounts, int maxPinAttempts, int lockoutMinutes, LongSupplier clock) {
        this.accounts = accounts;
        this.maxPinAttempts = Math.max(1, maxPinAttempts);
        this.lockoutMillis = Math.max(1, lockoutMinutes) * 60_000L;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- open account

    /** Validates every field at once (so the user sees all problems together) and opens the account. */
    public long openAccount(String nameIn, String addressIn, String phoneIn, String emailIn, String aadhaarIn,
                            String openingIn, char[] pin, char[] confirmPin) throws BankException {
        String name = Validator.clean(nameIn);
        String address = Validator.clean(addressIn);
        String phone = Validator.normalizePhone(phoneIn);
        String email = Validator.normalizeEmail(emailIn);
        String aadhaar = Validator.normalizeAadhaar(aadhaarIn);

        List<String> errors = new ArrayList<>();
        addIfError(errors, Validator.checkName(name));
        addIfError(errors, Validator.checkAddress(address));
        addIfError(errors, Validator.checkPhone(phone));
        addIfError(errors, Validator.checkEmail(email));
        addIfError(errors, Validator.checkAadhaar(aadhaar));

        BigDecimal opening = Validator.parseAmount(openingIn);
        if (Validator.clean(openingIn).isEmpty()) {
            errors.add("Opening deposit is required.");
        } else if (opening == null) {
            errors.add("Opening deposit must be a number with at most 2 decimal places (e.g. 5000 or 5000.50).");
        } else if (opening.compareTo(BankRules.MIN_BALANCE) < 0) {
            errors.add("Opening deposit must be at least " + Money.format(BankRules.MIN_BALANCE) + ".");
        } else if (opening.compareTo(BankRules.MAX_TRANSACTION) > 0) {
            errors.add("Opening deposit can be at most " + Money.format(BankRules.MAX_TRANSACTION) + ".");
        }
        addIfError(errors, Validator.checkNewPin(pin, confirmPin));

        try {
            // Only check duplicates for values that are themselves valid
            if (Validator.checkPhone(phone) == null && accounts.isTaken(Field.PHONE, phone, -1)) {
                errors.add("An account with this phone number already exists.");
            }
            if (Validator.checkEmail(email) == null && accounts.isTaken(Field.EMAIL, email, -1)) {
                errors.add("An account with this email already exists.");
            }
            if (Validator.checkAadhaar(aadhaar) == null && accounts.isTaken(Field.AADHAAR, aadhaar, -1)) {
                errors.add("An account with this Aadhaar number already exists.");
            }
            if (!errors.isEmpty()) throw new ValidationException(errors);

            String salt = Crypto.newSalt();
            return accounts.insert(name, address, phone, email, aadhaar,
                    Crypto.hashPin(pin, salt), salt, opening);
        } catch (SQLIntegrityConstraintViolationException e) {
            // Backup for the unique constraints in case two accounts are opened at the same moment
            throw new ValidationException("An account with this phone, email or Aadhaar number already exists.");
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // ---------------------------------------------------------------- sign-in (account number + PIN)

    /** Step 1: checks the account exists, is active and isn't locked. */
    public Account findUsableAccount(String accountNumberText) throws BankException {
        long acno = Validator.parseAccountNumber(accountNumberText);
        if (acno < 0) throw new BankException("Account number must contain digits only.", false);
        Account account = load(acno);
        ensureUsable(account);
        return account;
    }

    /** Step 2: verifies the PIN. Wrong PINs count towards a temporary lock. */
    public Account verifyPin(long acno, char[] pin) throws BankException {
        Account account = load(acno);
        ensureUsable(account);
        if (!Validator.isPinFormat(pin)) {
            throw new BankException("PIN must be exactly 4 digits.", false); // typo, not counted as an attempt
        }
        try {
            if (Crypto.verifyPin(pin, account.getPinSalt(), account.getPinHash())) {
                if (account.getFailedAttempts() > 0) accounts.resetFailedAttempts(acno);
                return account;
            }
            int attempts = accounts.incrementFailedAttempts(acno);
            if (attempts >= maxPinAttempts) {
                accounts.lockUntil(acno, clock.getAsLong() + lockoutMillis);
                throw new BankException("Incorrect PIN. Too many wrong attempts.\n"
                        + "This account is locked for " + lockoutMillis / 60_000 + " minute(s).");
            }
            int left = maxPinAttempts - attempts;
            throw new BankException("Incorrect PIN. " + left + (left == 1 ? " attempt" : " attempts")
                    + " left before the account is locked.", false);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // ---------------------------------------------------------------- money

    /** Validates an amount entered for a deposit or withdrawal. */
    public BigDecimal parseTransactionAmount(String text) throws BankException {
        if (Validator.clean(text).isEmpty()) throw new ValidationException("Please enter an amount.");
        BigDecimal amount = Validator.parseAmount(text);
        if (amount == null) {
            throw new ValidationException("Amount must be a positive number with at most 2 decimal places (e.g. 2500 or 2500.75).");
        }
        if (amount.signum() <= 0) throw new ValidationException("Amount must be greater than zero.");
        if (amount.compareTo(BankRules.MAX_TRANSACTION) > 0) {
            throw new ValidationException("The limit per transaction is " + Money.format(BankRules.MAX_TRANSACTION) + ".");
        }
        return amount;
    }

    public BigDecimal deposit(long acno, BigDecimal amount) throws BankException {
        try {
            if (!accounts.deposit(acno, amount, BankRules.MAX_BALANCE)) {
                ensureUsable(load(acno));
                throw new BankException("Deposit declined: the balance cannot exceed "
                        + Money.format(BankRules.MAX_BALANCE) + ".");
            }
            return accounts.getBalance(acno);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    public BigDecimal withdraw(long acno, BigDecimal amount) throws BankException {
        try {
            if (!accounts.withdraw(acno, amount, BankRules.MIN_BALANCE)) {
                Account account = load(acno);
                ensureUsable(account);
                BigDecimal available = account.getBalance().subtract(BankRules.MIN_BALANCE).max(BigDecimal.ZERO);
                throw new BankException("Insufficient balance.\n"
                        + "Current balance: " + Money.format(account.getBalance()) + "\n"
                        + "A minimum balance of " + Money.format(BankRules.MIN_BALANCE) + " must be kept, "
                        + "so you can withdraw up to " + Money.format(available) + ".");
            }
            return accounts.getBalance(acno);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    /** Highest amount that can be withdrawn right now. */
    public BigDecimal availableToWithdraw(Account account) {
        return account.getBalance().subtract(BankRules.MIN_BALANCE).max(BigDecimal.ZERO);
    }

    // ---------------------------------------------------------------- modify

    /** Validates and normalises a new value for a field; returns the value that will be saved. */
    public String prepareFieldUpdate(Account account, Field field, String input) throws BankException {
        String value;
        String error;
        String current;
        switch (field) {
            case NAME:
                value = Validator.clean(input);
                error = Validator.checkName(value);
                current = account.getName();
                break;
            case ADDRESS:
                value = Validator.clean(input);
                error = Validator.checkAddress(value);
                current = account.getAddress();
                break;
            case PHONE:
                value = Validator.normalizePhone(input);
                error = Validator.checkPhone(value);
                current = account.getPhone();
                break;
            case EMAIL:
                value = Validator.normalizeEmail(input);
                error = Validator.checkEmail(value);
                current = account.getEmail();
                break;
            default:
                throw new BankException("This detail cannot be changed.");
        }
        if (error != null) throw new ValidationException(error);
        if (value.equals(current)) throw new ValidationException("The new value is the same as the current one.");
        try {
            if (accounts.isTaken(field, value, account.getAccountNumber())) {
                throw new ValidationException("Another account already uses this " + field.name().toLowerCase() + ".");
            }
        } catch (SQLException e) {
            throw databaseError(e);
        }
        return value;
    }

    public void updateField(long acno, Field field, String preparedValue) throws BankException {
        try {
            ensureUsable(load(acno));
            accounts.updateField(acno, field, preparedValue);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ValidationException("Another account already uses this " + field.name().toLowerCase() + ".");
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    public void changePin(long acno, char[] newPin, char[] confirmPin) throws BankException {
        String error = Validator.checkNewPin(newPin, confirmPin);
        if (error != null) throw new ValidationException(error);
        Account account = load(acno);
        ensureUsable(account);
        if (Crypto.verifyPin(newPin, account.getPinSalt(), account.getPinHash())) {
            throw new ValidationException("The new PIN must be different from the current PIN.");
        }
        String salt = Crypto.newSalt();
        try {
            accounts.updatePin(acno, Crypto.hashPin(newPin, salt), salt);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // ---------------------------------------------------------------- helpers

    private Account load(long acno) throws BankException {
        try {
            Optional<Account> account = accounts.findByNumber(acno);
            return account.orElseThrow(() -> new BankException("No account found with number " + acno + ".", false));
        } catch (SQLException e) {
            throw databaseError(e);
        } catch (Crypto.DecryptionException e) {
            throw new BankException("This account's data could not be read. The encryption key in "
                    + "config/app.properties does not match the one used to create it.");
        }
    }

    private void ensureUsable(Account account) throws BankException {
        if (!account.isActive()) {
            throw new BankException("Account " + account.getAccountNumber() + " is " + account.getStatus().toLowerCase()
                    + " and cannot be used.");
        }
        long now = clock.getAsLong();
        if (account.isLocked(now)) {
            long minutes = Math.max(1, (account.getLockedUntilMillis() - now + 59_999) / 60_000);
            throw new BankException("Account " + account.getAccountNumber()
                    + " is temporarily locked after too many wrong PIN attempts.\nTry again in "
                    + minutes + " minute(s).");
        }
    }

    private static void addIfError(List<String> errors, String error) {
        if (error != null) errors.add(error);
    }

    /** Turns low-level SQL errors into messages that say what to fix. */
    public static BankException databaseError(SQLException e) {
        e.printStackTrace();
        String msg = String.valueOf(e.getMessage());
        String lower = msg.toLowerCase();
        if (lower.contains("no suitable driver")) {
            return new BankException("MySQL driver not found.\nPut the MySQL Connector/J .jar file in the lib folder.");
        }
        if (lower.contains("access denied")) {
            return new BankException("MySQL rejected the username or password.\nCheck db.user and db.password in config/app.properties.");
        }
        if (lower.contains("communications link failure") || lower.contains("connection refused")
                || lower.contains("could not connect") || lower.contains("socket")) {
            return new BankException("Cannot reach the MySQL server.\nMake sure the MySQL service is running, then try again.");
        }
        return new BankException("Database error: " + msg);
    }
}
