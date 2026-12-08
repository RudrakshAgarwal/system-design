# Double-Entry In-Memory Wallet & Ledger System

A thread-safe, idempotent **Wallet & Ledger** backend service built with **Java 17** and **Spring Boot 3.2.4** inside the `system-design` multi-module Maven repository.

It models how real fintech platforms (like stock brokers and payment wallets) safely move money, reserve pending funds (holds), prevent duplicate charges on retries, and maintain a tamper-proof audit trail—using purely in-memory storage that can be swapped to a database without changing business logic.

---

## 1. What This System Does (and Why It Works This Way)

If you store a user's money as a single `balance` number and simply do `balance = balance - 500`, things break fast in real financial apps: you cannot explain *where* the money went, retries can accidentally charge a user twice, and two simultaneous transfers can corrupt balances or deadlock the server.

This system solves those problems using **five core ideas**:

1. **Double-Entry Bookkeeping (No Money Appears or Disappears)**
   Every money movement creates an immutable `JournalEntry` containing at least two `LedgerLine` records—a **DEBIT (`-`)** and a **CREDIT (`+`)**—whose totals are always equal (`sum(DEBIT) == sum(CREDIT)`).
    * When Alice deposits ₹1,000, the system does **not** just add `1000` to Alice. It **debits `SYSTEM:FUNDING` by ₹1,000** and **credits `alice:AVAILABLE` by ₹1,000**.
    * At any point in time, if you add up the balances of every account in the system (user accounts + system accounts), the total is always strictly **₹0.00**.

2. **Two Sub-Accounts per Wallet (`AVAILABLE` and `HOLD`)**
   Every user `Wallet` owns two separate `Account`s:
    * `USER_AVAILABLE`: Money the user can spend, transfer, or withdraw right now.
    * `USER_HOLD`: Money temporarily reserved for an in-progress action (for example, blocking ₹400 as margin when placing a buy order).
    * Three pre-seeded **System Accounts** (`SYSTEM_FUNDING`, `SYSTEM_PAYOUT`, `SYSTEM_SETTLEMENT`) act as the platform's counterparties and are allowed to hold negative balances (`allowNegative = true`). User accounts can never go below `0.00`.

3. **Exact Money Math (`BigDecimal`)**
   All amounts use `BigDecimal` in `INR` (strictly 2 decimal places). Floating-point types (`double` / `float`) are never used so rounding errors cannot creep into financial totals.

4. **Strict Idempotency (Safe Retries)**
   Networks drop and users tap "Pay" twice. Every write operation requires a client-generated `idempotencyKey`.
    * Same key + same request details -> returns the **original saved result** without moving money again.
    * Same key + different amount or user -> rejected with an `IdempotencyConflictException` (`409 Conflict`).
    * Same key sent at the exact same millisecond by two threads -> the second request fails fast with `ConcurrentRequestException` (`409 Conflict`).

5. **Fine-Grained, Deadlock-Free Concurrency**
   Instead of one slow global lock for the entire application, `AccountLockManager` keeps one `ReentrantLock` per account.
    * Operations on Alice and Charlie run completely in parallel.
    * When an operation touches two accounts (like a transfer between Alice and Bob), locks are **always acquired in alphabetical order of `accountId`** (`alice:AVAILABLE` before `bob:AVAILABLE`) and released in reverse order. Even if Alice transfers to Bob at the exact moment Bob transfers to Alice, both threads ask for `alice:AVAILABLE` first—making deadlocks impossible.

---

## 2. Core Features

* **Wallet Management:** Create an INR wallet per user (`createWallet`), automatically provisioning `USER_AVAILABLE` and `USER_HOLD` sub-accounts.
* **Money Movements:** `deposit`, `withdraw`, and peer-to-peer `transfer`.
* **Two-Phase Holds (Escrow / Margin Blocking):**
    * `placeHold`: Moves funds from `USER_AVAILABLE` to `USER_HOLD` and creates an `ACTIVE` `Hold`.
    * `captureHold`: Settles an `ACTIVE` hold from `USER_HOLD` to `SYSTEM_SETTLEMENT` and marks it `CAPTURED`.
    * `releaseHold`: Refunds an `ACTIVE` hold from `USER_HOLD` back to `USER_AVAILABLE` and marks it `RELEASED`.
* **Fast Reads & Filtered Statements:**
    * `getBalance`: $O(1)$ read returning `availableBalance`, `heldBalance`, and `totalBalance`.
    * `getStatement`: Filter ledger lines by operation type, direction (`DEBIT`/`CREDIT`), time range, and min/max amount, with sorting (`ASC`/`DESC`) and pagination.

---

## 3. End-to-End Flow (Request to Balance Update)

The codebase cleanly separates **Write Operations (`W1` -> `W6`)** from **Read Operations (`R1` -> `R3`)**. All requests enter through a single front door: `WalletFacade`.

### Write Flow (`W1` -> `W6`)
Example: *Alice transfers ₹200 to Bob with key `tx-101`.*

* **W1 — Route through the Facade:** `WalletController` sends the request to `WalletFacade`, which delegates money operations (`deposit`, `withdraw`, `transfer`) to `WalletService` and hold operations (`placeHold`, `captureHold`, `releaseHold`) to `HoldService`.
* **W2 / W2a — Check Idempotency First:** Before touching any account locks, `IdempotencyService.execute()` builds a request fingerprint (e.g., `TRANSFER|alice|bob|200.00`) and atomically claims `tx-101` as `IN_PROGRESS` in `IdempotencyRepository`. If `tx-101` was already completed with the same fingerprint, the cached `JournalEntry` is returned immediately and steps `W3`–`W6` are skipped.
* **W3 — Build Balanced Debit/Credit Legs:** `WalletService` (or `HoldService`) asks `PostingStrategyFactory` for the matching `PostingStrategy`. For a transfer, `TransferPostingStrategy` returns two `PostingLeg`s: `DEBIT alice:AVAILABLE ₹200` and `CREDIT bob:AVAILABLE ₹200`.
    * *(Hold Guard `W3a`–`W3b`):* For `captureHold` and `releaseHold`, `HoldService` locks the involved accounts via `AccountLockManager` before checking `hold.isActive()` so two threads cannot capture and release the same hold simultaneously, then updates the `Hold` in `HoldRepository`.
* **W4 — Submit to the Single Ledger Engine:** The service hands the legs to `LedgerEngine.post()`. **No other class is allowed to change an account balance.**
* **W5 — Acquire Sorted Locks:** `LedgerEngine` verifies `sum(DEBIT) == sum(CREDIT)` and calls `AccountLockManager.executeWithLocks()`, which sorts all involved account IDs alphabetically and acquires their `ReentrantLock`s.
* **W6a / W6b — Validate, Update Balances & Append Ledger:** Inside the lock, `LedgerEngine` validates every account first (exists, `ACTIVE`, sufficient balance) so a failure leaves **zero partial changes**. Once validated:
    * **W6a:** Calls `account.applyDebit()` / `account.applyCredit()` and saves updated accounts to `AccountRepository`.
    * **W6b:** Creates an immutable `JournalEntry` containing the paired `LedgerLine`s (each stamped with `balanceAfter`) and appends it to `LedgerRepository`.
    * Finally, `AccountLockManager` unlocks accounts in reverse order, and `IdempotencyService` marks `tx-101` as `COMPLETED` with the saved response.

### Read Flow (`R1` -> `R3`)
Example: *Alice fetches her balance or filtered statement.*

* **R1 — Route Reads Directly:** `WalletFacade` delegates `getBalance()` and `getStatement()` to `StatementQueryService`—completely bypassing `IdempotencyService` and `AccountLockManager`.
* **R2a / R2b / R2c — Fetch Data:** `StatementQueryService` resolves the user's `Wallet` (`WalletRepository`), reads current `volatile` balances from `AccountRepository` (`R2b`), or fetches immutable `LedgerLine` snapshots from `LedgerRepository` (`R2c`).
* **R3a–R3d — Filter, Sort & Return:** For statements, `StatementQueryService` turns `StatementFilter` criteria (`R3b`) into a composable `LedgerFilterSpec` (`R3a`), filters and sorts the lines, slices the requested page, and returns a `StatementPage` (`R3c`). For balances, it returns a `WalletBalance` (`R3d`).

---

## 4. Design Patterns Used (In Plain Terms)

| Pattern | Where It Lives | Why We Used It |
| :--- | :--- | :--- |
| **Facade** | `WalletFacade` | Gives callers and REST controllers one clean entry point instead of juggling 3 services. |
| **Execute-Around (Lambda Wrapper)** | `IdempotencyService`, `AccountLockManager` | Wraps actions in `Supplier<T>` so idempotency checks and `lock() / finally { unlock() }` are written once and never forgotten. |
| **Strategy + Factory** | `PostingStrategy`, `PostingStrategyFactory` | Each operation builds its own debit/credit legs. Adding `CASHBACK` or `PLATFORM_FEE` takes one new class without editing `LedgerEngine`. |
| **Repository** | `WalletRepository`, `AccountRepository`, `LedgerRepository`, `HoldRepository`, `IdempotencyRepository` | Hides `ConcurrentHashMap` storage behind interfaces so swapping to PostgreSQL or Redis does not touch business logic. |
| **Specification + Builder** | `LedgerFilterSpec`, `StatementFilter` | Lets callers combine optional statement filters cleanly using `.and(...)` instead of writing dozens of custom query methods. |
| **Enum-Guarded State Machine** | `Hold` (`ACTIVE` -> `CAPTURED` / `RELEASED`) | Enforces legal status transitions inside the entity so a closed hold can never be captured or released again. |

---

## 5. Tech Stack & Project Structure

### Tech Stack
* **Language & Framework:** Java 17, Spring Boot 3.2.4 (`web`, `validation`, `actuator`)
* **Build Tool:** Maven (child module of `com.systemdesign:system-design:1.0-SNAPSHOT`)
* **Utilities:** Lombok
* **API Documentation:** `springdoc-openapi-starter-webmvc-ui` (`2.3.0`)
* **Observability:** Micrometer Tracing (Brave `traceId`/`spanId`) + `loki-logback-appender` (`1.6.0`)
* **Testing:** JUnit 5, Spring MockMvc, `ExecutorService` + `CountDownLatch` multi-threaded stress tests
* **Containerization:** Docker (`eclipse-temurin:17-jre`)

### Package Layout
```text
solutions/wallet-ledger-system/src/main/java/com/systemdesign/wallet/
├── api/            # WalletController, request/error DTOs, GlobalExceptionHandler
├── config/         # OpenApiConfig, SystemAccountSeeder (seeds 3 SYSTEM accounts)
├── core/           # AccountLockManager, IdempotencyService, LedgerEngine
├── domain/
│   ├── enums/      # AccountType, AccountStatus, Currency, EntryDirection, HoldStatus, etc.
│   ├── exception/  # WalletDomainException hierarchy (400/404/409/422/423 mappings)
│   └── model/      # Wallet, Account, JournalEntry, LedgerLine, Hold, IdempotencyRecord, etc.
├── facade/         # WalletFacade (single public entry point)
├── repository/     # 5 Repository interfaces + inmemory/ ConcurrentHashMap implementations
├── service/        # WalletService, HoldService, StatementQueryService
├── specification/  # LedgerFilterSpec, LedgerFilterSpecs
└── strategy/       # PostingStrategy, PostingStrategyFactory, 6 operation strategies
```

---

## 6. Getting Started (Build, Run & Test)

Run all commands from the root `system-design/` directory.

### Run Unit, Concurrency & Integration Tests
```bash
mvn -pl solutions/wallet-ledger-system test
```
This runs:
* `WalletLedgerConcurrencyTest`: Pure-Java multi-threaded stress tests proving **zero deadlocks** (200 opposite-direction transfers), **zero overdrafts** (50 concurrent withdrawals), **strict idempotency** (30 simultaneous duplicate retries), **race-free hold transitions** (20 threads racing capture vs. release), and the **global zero-sum invariant**.
* `WalletFacadeIntegrationTest`: Full Spring Boot `MockMvc` end-to-end API and error-mapping tests.

### Run the Application Locally
```bash
mvn -pl solutions/wallet-ledger-system spring-boot:run
```
The service starts on port **`8085`** (no external database, Redis, or Kafka required).

### Build Docker Image (Optional)
```bash
mvn -pl solutions/wallet-ledger-system clean package -DskipTests
docker build -t wallet-ledger-system:latest solutions/wallet-ledger-system
docker run -p 8085:8085 wallet-ledger-system:latest
```

---

## 7. Swagger / OpenAPI Documentation

Once the application is running, explore and test all endpoints interactively via Swagger UI:

* **Local Swagger UI:** `http://localhost:8085/swagger-ui.html`
* **OpenAPI JSON Spec:** `http://localhost:8085/v3/api-docs`
* **Deployed Environment Swagger URL:** `<REPLACE_WITH_DEPLOYED_BASE_URL>/swagger-ui.html`

> **Health & Metrics:** `http://localhost:8085/actuator/health`

---

## 8. How This System Scales to Production

Because business rules are decoupled behind repository and locking abstractions, evolving this single-JVM in-memory service into a horizontally scaled production fintech backend requires targeted infrastructure swaps rather than rewriting core domain logic:

| Concern | Current (In-Memory LLD) | Production Scale-Up Path                                                                                                                                                                                                                                                           |
| :--- | :--- |:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Storage & Durability** | 5 `InMemory*Repository` classes (`ConcurrentHashMap`) | Swap to **PostgreSQL** implementations using ACID transactions (`@Transactional`). Keep `journal_entries` and `ledger_lines` append-only and partitioned by date.                                                                                                                  |
| **Multi-Instance Locking** | In-JVM `AccountLockManager` (`ReentrantLock` in sorted order) | Use PostgreSQL row-level pessimistic locking (`SELECT ... FROM accounts WHERE account_id IN (...) ORDER BY account_id FOR UPDATE`) inside the DB transaction - preserving the exact same deadlock-free sorted locking rule across multiple service pods.                           |
| **Distributed Idempotency** | `InMemoryIdempotencyRepository` | Enforce a `UNIQUE` index on `idempotency_key` in PostgreSQL (within the same ACID transaction as ledger posting) or front it with **Redis** (`SET key value NX EX`) for fast duplicate rejection and TTL cleanup.                                                                  |
| **High-Volume Statement Reads** | In-memory filtering via `StatementQueryService` | Route `StatementQueryService` to **PostgreSQL Read Replicas** with composite indexes on `(account_id, created_at DESC)`, or publish committed `JournalEntry` events via the **Transactional Outbox Pattern + Kafka** into Elasticsearch / ClickHouse for heavy analytical queries. |
| **Hot System Accounts** | Single `SYSTEM:FUNDING` / `SYSTEM:SETTLEMENT` accounts | Under extreme write throughput, shard hot system accounts into `N` sub-accounts (e.g., `SYSTEM:FUNDING_0` … `SYSTEM:FUNDING_15`) selected by `hash(userId) % N` to eliminate lock contention on system rows while keeping global zero-sum reconciliation intact.                   |