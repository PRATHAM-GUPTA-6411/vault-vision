package com.vaultvision.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Owns the MySQL connection and reconnects automatically if it drops (e.g. MySQL restarted). */
public final class Database implements AutoCloseable {

    static final String CREATE_ACCOUNTS_TABLE =
            "CREATE TABLE IF NOT EXISTS accounts ("
            + " acno BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,"
            + " name_enc TEXT NOT NULL,"
            + " address_enc TEXT NOT NULL,"
            + " phone_enc TEXT NOT NULL,"
            + " email_enc TEXT NOT NULL,"
            + " aadhaar_enc TEXT NOT NULL,"
            + " phone_idx CHAR(64) NOT NULL,"
            + " email_idx CHAR(64) NOT NULL,"
            + " aadhaar_idx CHAR(64) NOT NULL,"
            + " pin_hash VARCHAR(64) NOT NULL,"
            + " pin_salt VARCHAR(32) NOT NULL,"
            + " status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',"
            + " balance DECIMAL(15,2) NOT NULL,"
            + " failed_attempts INT NOT NULL DEFAULT 0,"
            + " locked_until BIGINT NOT NULL DEFAULT 0,"
            + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
            + " CONSTRAINT uq_accounts_phone UNIQUE (phone_idx),"
            + " CONSTRAINT uq_accounts_email UNIQUE (email_idx),"
            + " CONSTRAINT uq_accounts_aadhaar UNIQUE (aadhaar_idx),"
            + " CONSTRAINT chk_accounts_balance CHECK (balance >= 0)"
            + ") AUTO_INCREMENT = 100001";

    private final String url;
    private final String user;
    private final String password;
    private Connection connection;
    private boolean schemaReady;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Returns a live connection, (re)connecting and creating the table if needed. */
    public synchronized Connection get() throws SQLException {
        if (connection == null || !connection.isValid(2)) {
            closeQuietly();
            connection = DriverManager.getConnection(url, user, password);
        }
        if (!schemaReady) {
            try (Statement st = connection.createStatement()) {
                st.execute(CREATE_ACCOUNTS_TABLE);
            }
            schemaReady = true;
        }
        return connection;
    }

    private void closeQuietly() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // connection was already broken
            }
            connection = null;
        }
    }

    @Override
    public synchronized void close() {
        closeQuietly();
    }
}
