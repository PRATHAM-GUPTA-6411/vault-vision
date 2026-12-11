package com.vaultvision.db;

import com.vaultvision.model.Account;
import com.vaultvision.security.Crypto;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** All SQL lives here. Every statement is parameterised and closed with try-with-resources. */
public final class AccountRepository {

    /** Fields a customer may change. Column names come from this enum only, never from user input. */
    public enum Field {
        NAME("name_enc", null),
        ADDRESS("address_enc", null),
        PHONE("phone_enc", "phone_idx"),
        EMAIL("email_enc", "email_idx"),
        AADHAAR("aadhaar_enc", "aadhaar_idx");

        final String column;
        final String indexColumn;

        Field(String column, String indexColumn) {
            this.column = column;
            this.indexColumn = indexColumn;
        }
    }

    private final Database db;
    private final Crypto crypto;

    public AccountRepository(Database db, Crypto crypto) {
        this.db = db;
        this.crypto = crypto;
    }

    public long insert(String name, String address, String phone, String email, String aadhaar,
                       String pinHash, String pinSalt, BigDecimal openingBalance) throws SQLException {
        String sql = "INSERT INTO accounts (name_enc, address_enc, phone_enc, email_enc, aadhaar_enc,"
                + " phone_idx, email_idx, aadhaar_idx, pin_hash, pin_salt, status, balance)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = db.get().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, crypto.encrypt(name));
            ps.setString(2, crypto.encrypt(address));
            ps.setString(3, crypto.encrypt(phone));
            ps.setString(4, crypto.encrypt(email));
            ps.setString(5, crypto.encrypt(aadhaar));
            ps.setString(6, crypto.blindIndex(phone));
            ps.setString(7, crypto.blindIndex(email));
            ps.setString(8, crypto.blindIndex(aadhaar));
            ps.setString(9, pinHash);
            ps.setString(10, pinSalt);
            ps.setString(11, Account.STATUS_ACTIVE);
            ps.setBigDecimal(12, openingBalance);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No account number was generated");
                return keys.getLong(1);
            }
        }
    }

    public Optional<Account> findByNumber(long acno) throws SQLException {
        String sql = "SELECT * FROM accounts WHERE acno = ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setLong(1, acno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Account(
                        rs.getLong("acno"),
                        crypto.decrypt(rs.getString("name_enc")),
                        crypto.decrypt(rs.getString("address_enc")),
                        crypto.decrypt(rs.getString("phone_enc")),
                        crypto.decrypt(rs.getString("email_enc")),
                        crypto.decrypt(rs.getString("aadhaar_enc")),
                        rs.getString("status"),
                        rs.getBigDecimal("balance"),
                        rs.getInt("failed_attempts"),
                        rs.getLong("locked_until"),
                        rs.getString("pin_hash"),
                        rs.getString("pin_salt")));
            }
        }
    }

    /** True if another account (other than excludeAcno) already uses this phone/email/Aadhaar. */
    public boolean isTaken(Field field, String normalizedValue, long excludeAcno) throws SQLException {
        if (field.indexColumn == null) return false;
        String sql = "SELECT 1 FROM accounts WHERE " + field.indexColumn + " = ? AND acno <> ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setString(1, crypto.blindIndex(normalizedValue));
            ps.setLong(2, excludeAcno);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void updateField(long acno, Field field, String newValue) throws SQLException {
        String sql = field.indexColumn == null
                ? "UPDATE accounts SET " + field.column + " = ? WHERE acno = ?"
                : "UPDATE accounts SET " + field.column + " = ?, " + field.indexColumn + " = ? WHERE acno = ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, crypto.encrypt(newValue));
            if (field.indexColumn != null) ps.setString(i++, crypto.blindIndex(newValue));
            ps.setLong(i, acno);
            ps.executeUpdate();
        }
    }

    public void updatePin(long acno, String pinHash, String pinSalt) throws SQLException {
        String sql = "UPDATE accounts SET pin_hash = ?, pin_salt = ? WHERE acno = ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setString(1, pinHash);
            ps.setString(2, pinSalt);
            ps.setLong(3, acno);
            ps.executeUpdate();
        }
    }

    /** Adds one failed PIN attempt and returns the new count. */
    public int incrementFailedAttempts(long acno) throws SQLException {
        Connection c = db.get();
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE accounts SET failed_attempts = failed_attempts + 1 WHERE acno = ?")) {
            ps.setLong(1, acno);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT failed_attempts FROM accounts WHERE acno = ?")) {
            ps.setLong(1, acno);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void lockUntil(long acno, long lockedUntilMillis) throws SQLException {
        String sql = "UPDATE accounts SET failed_attempts = 0, locked_until = ? WHERE acno = ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setLong(1, lockedUntilMillis);
            ps.setLong(2, acno);
            ps.executeUpdate();
        }
    }

    public void resetFailedAttempts(long acno) throws SQLException {
        String sql = "UPDATE accounts SET failed_attempts = 0, locked_until = 0 WHERE acno = ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setLong(1, acno);
            ps.executeUpdate();
        }
    }

    /** Atomic deposit; returns false if it would push the balance over maxBalance. */
    public boolean deposit(long acno, BigDecimal amount, BigDecimal maxBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = balance + ?"
                + " WHERE acno = ? AND status = 'ACTIVE' AND balance + ? <= ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, acno);
            ps.setBigDecimal(3, amount);
            ps.setBigDecimal(4, maxBalance);
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * Atomic withdrawal: the balance check and the subtraction happen in one statement,
     * so two simultaneous withdrawals can never overdraw the account.
     */
    public boolean withdraw(long acno, BigDecimal amount, BigDecimal minBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = balance - ?"
                + " WHERE acno = ? AND status = 'ACTIVE' AND balance - ? >= ?";
        try (PreparedStatement ps = db.get().prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, acno);
            ps.setBigDecimal(3, amount);
            ps.setBigDecimal(4, minBalance);
            return ps.executeUpdate() == 1;
        }
    }

    public BigDecimal getBalance(long acno) throws SQLException {
        try (PreparedStatement ps = db.get().prepareStatement("SELECT balance FROM accounts WHERE acno = ?")) {
            ps.setLong(1, acno);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Account " + acno + " disappeared");
                return rs.getBigDecimal(1);
            }
        }
    }
}
