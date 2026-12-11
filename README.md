# Vault Vision 🏦

A desktop banking system built with **Java Swing** and **MySQL**. Customers can open accounts, view and update their details, and deposit or withdraw money, with real input validation and security built in.

> *Secure. Simple. Smart.*

## Features

- **Open an account**, with field-by-field validation. If anything is wrong, the form reopens with your input kept and every problem listed.
- **View account details**, with the Aadhaar number masked as `XXXX XXXX 1234`.
- **Deposit / Withdraw**, with a confirmation step, a per-transaction limit, a minimum balance rule and Indian number formatting (`Rs. 1,23,456.00`).
- **Modify details** (name, address, mobile, email) or **change PIN**.
- **PIN lockout**: 3 wrong attempts lock the account for 5 minutes (configurable).

## Security design

| What | How |
|---|---|
| PIN | Never stored. Hashed with **PBKDF2-HMAC-SHA256** (120,000 iterations, per-account random salt) and compared in constant time. |
| Personal details | Encrypted with **AES-256-GCM** (random IV per value, authenticated). |
| Duplicate detection | **HMAC-SHA256 blind indexes** enforce one account per phone, email and Aadhaar without decrypting anything. |
| Brute force | Failed-attempt counter with temporary lockout. |
| SQL injection | Every query is a `PreparedStatement`; column names come from a fixed enum. |
| Secrets | DB password and encryption key live in `config/app.properties`, which is excluded from Git. |
| Concurrency | Withdrawals check and update the balance in a **single atomic SQL statement**, so the account can't be overdrawn. |

Only the JDK's built-in `javax.crypto` is used; no extra libraries.

## Validation rules

| Field | Rule |
|---|---|
| Name | 2–60 letters (spaces, `.`, `'`, `-` allowed) |
| Address | 5–200 characters |
| Mobile | 10 digits starting with 6–9 |
| Email | Standard `name@domain.tld` format |
| Aadhaar | 12 digits, not starting with 0 or 1 |
| PIN | 4 digits, not trivial (`1111`, `1234`, `4321`…), entered twice |
| Amounts | Positive, max 2 decimals, max Rs. 10,00,000 per transaction |
| Balance | Minimum Rs. 500 must remain |

## Project structure

```
src/com/vaultvision/
├── App.java                 entry point
├── config/AppConfig.java    loads config/app.properties
├── db/                      connection (auto-reconnect) + all SQL
├── model/Account.java
├── security/Crypto.java     AES-GCM, HMAC blind index, PBKDF2
├── service/                 business rules, validation, lockout
├── ui/                      Swing windows and dialogs
└── util/                    validation (regex) and money formatting
resources/images/            background and logo
db/schema.sql                database schema (also created automatically)
```

## Running it

**Requirements:** JDK 17+, MySQL 8.0.16+, IntelliJ IDEA.

1. Clone the repo and open the folder in IntelliJ.
2. Download the MySQL driver into `lib/` (see [lib/README.md](lib/README.md)).
3. Copy `config/app.properties.example` to `config/app.properties` and set `db.password`.
4. Run the **Vault Vision** configuration (main class `com.vaultvision.App`).

The database and table are created automatically on first run, and an encryption key is generated and saved into your config file. Account numbers start at `100001`.

## Screenshots

<!-- Add screenshots to a docs/ folder and link them here -->
