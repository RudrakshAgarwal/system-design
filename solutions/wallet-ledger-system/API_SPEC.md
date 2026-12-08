# Wallet & Ledger System - API Specification

This document describes every REST API exposed by the **Double-Entry In-Memory Wallet & Ledger System** (`WalletController` -> `WalletFacade`).

---

## 1. Base URL & General Rules

* **Local Base URL:** `http://localhost:8085/api/v1/wallets`
* **Swagger UI:** `http://localhost:8085/swagger-ui.html`
* **OpenAPI Spec:** `http://localhost:8085/v3/api-docs`
* **Content Type:** All request and response bodies use `application/json`.
* **Currency & Money Format:** All amounts are in **INR** using exact decimal math (`BigDecimal`) with at most **2 decimal places** (minimum `0.01`).
* **Timestamps:** All timestamps use UTC ISO-8601 format (e.g., `2026-11-30T15:10:00Z`).

### Endpoint Quick Reference

| # | Action | Method & Path | Success Status | Idempotent? |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Create Wallet | `POST /api/v1/wallets` | `201 Created` | No (rejects duplicate user) |
| 2 | Deposit Money | `POST /api/v1/wallets/{userId}/deposits` | `200 OK` | Yes (`idempotencyKey`) |
| 3 | Withdraw Money | `POST /api/v1/wallets/{userId}/withdrawals` | `200 OK` | Yes (`idempotencyKey`) |
| 4 | Peer-to-Peer Transfer | `POST /api/v1/wallets/transfers` | `200 OK` | Yes (`idempotencyKey`) |
| 5 | Place Hold (Block Funds) | `POST /api/v1/wallets/{userId}/holds` | `201 Created` | Yes (`idempotencyKey`) |
| 6 | Capture Hold (Settle Funds) | `POST /api/v1/wallets/holds/{holdId}/capture` | `200 OK` | Yes (`idempotencyKey`) |
| 7 | Release Hold (Refund Funds) | `POST /api/v1/wallets/holds/{holdId}/release` | `200 OK` | Yes (`idempotencyKey`) |
| 8 | Get Balance | `GET /api/v1/wallets/{userId}/balance` | `200 OK` | Safe Read |
| 9 | Get Filtered Statement | `GET /api/v1/wallets/{userId}/statement` | `200 OK` | Safe Read |

---

## 2. Validation & Idempotency Behavior

### Input Validation Rules
Before any money moves, Spring Bean Validation and domain checks enforce:
* **IDs & Keys:** `userId`, `fromUserId`, `toUserId`, and `idempotencyKey` must not be null or blank.
* **Amounts:** Must be non-null, at least `0.01`, at most `15` integer digits, and at most `2` decimal places (`100.125` is rejected with `400 Bad Request`).
* **Self-Transfers:** Transferring from a user to themselves (`fromUserId == toUserId`) is rejected with `400 Bad Request`.

### How Idempotency Works (Safe Retries)
Every money-moving API requires a unique client-generated `idempotencyKey` (for example, a UUID tied to a checkout or order attempt). Internally, the service creates a **request fingerprint** combining the operation type, user/hold IDs, and normalized amount (e.g., `TRANSFER|alice|bob|200.00`).

| Scenario | What Happens | HTTP Status & Result |
| :--- | :--- | :--- |
| **First-time request** | Key is claimed as `IN_PROGRESS`, ledger posts the double-entry, key is marked `COMPLETED` with the saved response. | `200 OK` or `201 Created` with new `JournalEntry` / `Hold`. |
| **Safe retry (same key + same payload)** | Service finds the `COMPLETED` key and verifies the fingerprint matches. Skips locking and ledger writes completely. | `200 OK` or `201 Created` returning the **exact same original response** (`entryId` / `holdId`). |
| **Tampered retry (same key + different amount or user)** | Fingerprint mismatch detected (e.g., retrying a ₹500 deposit key with ₹750). | `409 Conflict` (`IDEMPOTENCY_CONFLICT`). |
| **Simultaneous duplicate (2 requests at the same millisecond)** | First thread owns the `IN_PROGRESS` key; second thread fails fast without waiting or double-charging. | `409 Conflict` (`CONCURRENT_REQUEST`) — client can retry shortly. |
| **Retry after a failed attempt** | If the first attempt failed (for example, `INSUFFICIENT_BALANCE`), the `IN_PROGRESS` key is deleted so the caller is not permanently locked out after fixing the issue. | Client can retry once the issue (e.g., adding funds) is resolved. |

---

## 3. Endpoint Specifications

### 3.1 Create Wallet
Creates one INR wallet for a user and automatically provisions two sub-accounts (`{userId}:AVAILABLE` and `{userId}:HOLD`), both starting at `0.00`.

* **Endpoint:** `POST /api/v1/wallets`

**Request Body:**
```json
{
  "userId": "alice"
}
```

**Success Response (`201 Created`):**
```json
{
  "walletId": "WAL-9f1a4b2c-1d2e-4f5a-8b9c-0d1e2f3a4b5c",
  "userId": "alice",
  "availableAccountId": "alice:AVAILABLE",
  "holdAccountId": "alice:HOLD",
  "status": "ACTIVE",
  "active": true,
  "createdAt": "2026-11-30T15:00:00Z"
}
```

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR`) — `userId` is missing or blank.
* `409 Conflict` (`WALLET_ALREADY_EXISTS`) — A wallet already exists for this `userId`.

---

### 3.2 Deposit Money
Adds funds to a user's `AVAILABLE` account by debiting `SYSTEM:FUNDING` and crediting `{userId}:AVAILABLE`.

* **Endpoint:** `POST /api/v1/wallets/{userId}/deposits`

**Request Body:**
```json
{
  "amount": 1000.00,
  "idempotencyKey": "dep-alice-001",
  "description": "UPI funding"
}
```

**Success Response (`200 OK`):**
```json
{
  "entryId": "JE-11a2b3c4-5678-49ab-cdef-0123456789ab",
  "idempotencyKey": "dep-alice-001",
  "operationType": "DEPOSIT",
  "referenceId": "WAL-9f1a4b2c-1d2e-4f5a-8b9c-0d1e2f3a4b5c",
  "description": "UPI funding",
  "lines": [
    {
      "lineId": "LL-001",
      "entryId": "JE-11a2b3c4-5678-49ab-cdef-0123456789ab",
      "accountId": "SYSTEM:FUNDING",
      "direction": "DEBIT",
      "amount": 1000.00,
      "balanceAfter": -1000.00,
      "operationType": "DEPOSIT",
      "createdAt": "2026-11-30T15:01:00Z"
    },
    {
      "lineId": "LL-002",
      "entryId": "JE-11a2b3c4-5678-49ab-cdef-0123456789ab",
      "accountId": "alice:AVAILABLE",
      "direction": "CREDIT",
      "amount": 1000.00,
      "balanceAfter": 1000.00,
      "operationType": "DEPOSIT",
      "createdAt": "2026-11-30T15:01:00Z"
    }
  ],
  "createdAt": "2026-11-30T15:01:00Z"
}
```

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR` / `INVALID_AMOUNT`) - Invalid amount or blank `idempotencyKey`.
* `404 Not Found` (`WALLET_NOT_FOUND`) - User does not have a wallet.
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`) - Key reused with different payload or currently running.
* `423 Locked` (`ACCOUNT_FROZEN`) - User's account is frozen.

---

### 3.3 Withdraw Money
Moves funds out of a user's `AVAILABLE` account by debiting `{userId}:AVAILABLE` and crediting `SYSTEM:PAYOUT`.

* **Endpoint:** `POST /api/v1/wallets/{userId}/withdrawals`

**Request Body:**
```json
{
  "amount": 250.00,
  "idempotencyKey": "wd-alice-001",
  "description": "Bank account payout"
}
```

**Success Response (`200 OK`):**
Returns a `JournalEntry` with `"operationType": "WITHDRAW"` and two `LedgerLine`s:
* `DEBIT` on `alice:AVAILABLE` (`amount: 250.00`, `balanceAfter: 750.00`)
* `CREDIT` on `SYSTEM:PAYOUT` (`amount: 250.00`, `balanceAfter: 250.00`)

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR` / `INVALID_AMOUNT`)
* `404 Not Found` (`WALLET_NOT_FOUND`)
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`)
* `422 Unprocessable Entity` (`INSUFFICIENT_BALANCE`) — Available balance is less than the requested withdrawal amount.
* `423 Locked` (`ACCOUNT_FROZEN`)

---

### 3.4 Peer-to-Peer Transfer
Transfers funds between two users by debiting `{fromUserId}:AVAILABLE` and crediting `{toUserId}:AVAILABLE`. Account locks are always acquired in alphabetical order so opposing transfers never deadlock.

* **Endpoint:** `POST /api/v1/wallets/transfers`

**Request Body:**
```json
{
  "fromUserId": "alice",
  "toUserId": "bob",
  "amount": 200.00,
  "idempotencyKey": "trf-alice-bob-001",
  "description": "Split dinner bill"
}
```

**Success Response (`200 OK`):**
```json
{
  "entryId": "JE-22b3c4d5-6789-40ab-cdef-1234567890ab",
  "idempotencyKey": "trf-alice-bob-001",
  "operationType": "TRANSFER",
  "referenceId": "WAL-alice-id->WAL-bob-id",
  "description": "Split dinner bill",
  "lines": [
    {
      "lineId": "LL-005",
      "entryId": "JE-22b3c4d5-6789-40ab-cdef-1234567890ab",
      "accountId": "alice:AVAILABLE",
      "direction": "DEBIT",
      "amount": 200.00,
      "balanceAfter": 550.00,
      "operationType": "TRANSFER",
      "createdAt": "2026-11-30T15:05:00Z"
    },
    {
      "lineId": "LL-006",
      "entryId": "JE-22b3c4d5-6789-40ab-cdef-1234567890ab",
      "accountId": "bob:AVAILABLE",
      "direction": "CREDIT",
      "amount": 200.00,
      "balanceAfter": 200.00,
      "operationType": "TRANSFER",
      "createdAt": "2026-11-30T15:05:00Z"
    }
  ],
  "createdAt": "2026-11-30T15:05:00Z"
}
```

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR` / `INVALID_OPERATION`) — Invalid fields or `fromUserId` equals `toUserId`.
* `404 Not Found` (`WALLET_NOT_FOUND`) — Either sender or receiver wallet does not exist.
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`)
* `422 Unprocessable Entity` (`INSUFFICIENT_BALANCE`) — Sender does not have enough `AVAILABLE` balance.
* `423 Locked` (`ACCOUNT_FROZEN`) — Either account is frozen.

---

### 3.5 Place Hold (Reserve Funds)
Temporarily blocks funds for an in-progress transaction (such as blocking order margin). Internally debits `{userId}:AVAILABLE`, credits `{userId}:HOLD`, and creates an `ACTIVE` `Hold` record.

* **Endpoint:** `POST /api/v1/wallets/{userId}/holds`

**Request Body:**
```json
{
  "amount": 400.00,
  "idempotencyKey": "hold-alice-order-42",
  "description": "Margin block for RELIANCE buy order"
}
```

**Success Response (`201 Created`):**
```json
{
  "holdId": "HLD-77a8b9c0-1122-4333-8444-555566667777",
  "userId": "alice",
  "amount": 400.00,
  "status": "ACTIVE",
  "active": true,
  "placeEntryId": "JE-33c4d5e6-7890-41ab-cdef-2345678901ab",
  "settlementEntryId": null,
  "createdAt": "2026-11-30T15:06:00Z",
  "updatedAt": "2026-11-30T15:06:00Z"
}
```

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR` / `INVALID_AMOUNT`)
* `404 Not Found` (`WALLET_NOT_FOUND`)
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`)
* `422 Unprocessable Entity` (`INSUFFICIENT_BALANCE`) — Not enough `AVAILABLE` funds to block.
* `423 Locked` (`ACCOUNT_FROZEN`)

---

### 3.6 Capture Hold (Settle Reserved Funds)
Finalizes an `ACTIVE` hold (for example, when a buy order executes). Moves the full held amount from `{userId}:HOLD` (`DEBIT`) to `SYSTEM:SETTLEMENT` (`CREDIT`) and transitions the hold status to `CAPTURED`.

* **Endpoint:** `POST /api/v1/wallets/holds/{holdId}/capture`

**Request Body:**
```json
{
  "idempotencyKey": "cap-order-42"
}
```

**Success Response (`200 OK`):**
Returns a `JournalEntry` with `"operationType": "HOLD_CAPTURE"`, `"referenceId": "<holdId>"`, and two `LedgerLine`s:
* `DEBIT` on `alice:HOLD` (`amount: 400.00`, `balanceAfter: 0.00`)
* `CREDIT` on `SYSTEM:SETTLEMENT` (`amount: 400.00`, `balanceAfter: 400.00`)

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR`) — Missing or blank `idempotencyKey`.
* `404 Not Found` (`HOLD_NOT_FOUND`) — `holdId` does not exist.
* `409 Conflict` (`INVALID_HOLD_STATE`) — Hold is already `CAPTURED` or `RELEASED`.
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`)
* `423 Locked` (`ACCOUNT_FROZEN`)

---

### 3.7 Release Hold (Cancel & Refund Reserved Funds)
Cancels an `ACTIVE` hold (for example, when a buy order is cancelled). Moves the full held amount from `{userId}:HOLD` (`DEBIT`) back to `{userId}:AVAILABLE` (`CREDIT`) and transitions the hold status to `RELEASED`.

* **Endpoint:** `POST /api/v1/wallets/holds/{holdId}/release`

**Request Body:**
```json
{
  "idempotencyKey": "rel-order-42"
}
```

**Success Response (`200 OK`):**
Returns a `JournalEntry` with `"operationType": "HOLD_RELEASE"`, `"referenceId": "<holdId>"`, and two `LedgerLine`s:
* `DEBIT` on `alice:HOLD` (`amount: 400.00`, `balanceAfter: 0.00`)
* `CREDIT` on `alice:AVAILABLE` (`amount: 400.00`, `balanceAfter: 550.00`)

**Possible Errors:**
* `400 Bad Request` (`VALIDATION_ERROR`)
* `404 Not Found` (`HOLD_NOT_FOUND`)
* `409 Conflict` (`INVALID_HOLD_STATE`) — Hold is already `CAPTURED` or `RELEASED`.
* `409 Conflict` (`IDEMPOTENCY_CONFLICT` / `CONCURRENT_REQUEST`)
* `423 Locked` (`ACCOUNT_FROZEN`)

---

### 3.8 Get Balance
Fast $O(1)$ read returning the user's current `availableBalance`, `heldBalance`, and `totalBalance` (`available + held`). Bypasses locks and idempotency checks.

* **Endpoint:** `GET /api/v1/wallets/{userId}/balance`

**Success Response (`200 OK`):**
```json
{
  "userId": "alice",
  "availableBalance": 150.00,
  "heldBalance": 400.00,
  "totalBalance": 550.00
}
```

**Possible Errors:**
* `404 Not Found` (`WALLET_NOT_FOUND`) — User does not have a wallet.

---

### 3.9 Get Filtered Statement
Queries ledger lines across both the user's `AVAILABLE` and `HOLD` sub-accounts with optional filters, sorting, and pagination.

* **Endpoint:** `GET /api/v1/wallets/{userId}/statement`

**Query Parameters (All Optional):**

| Parameter | Type | Default | Description & Rules |
| :--- | :--- | :--- | :--- |
| `operationTypes` | Comma-separated / repeated enum | All | Any of `DEPOSIT`, `WITHDRAW`, `TRANSFER`, `HOLD_PLACE`, `HOLD_CAPTURE`, `HOLD_RELEASE` |
| `direction` | Enum | Both | `DEBIT` or `CREDIT` |
| `fromTime` | ISO-8601 Instant | None | Include lines at or after this timestamp (`2026-11-30T00:00:00Z`) |
| `toTime` | ISO-8601 Instant | None | Include lines at or before this timestamp (must not be earlier than `fromTime`) |
| `minAmount` | Decimal | None | Minimum line amount (must be `0` or greater) |
| `maxAmount` | Decimal | None | Maximum line amount (must be `minAmount` or greater) |
| `sortOrder` | Enum | `DESC` | `DESC` (newest first) or `ASC` (oldest first) |
| `page` | Integer | `0` | Zero-based page index (must be `0` or greater) |
| `pageSize` | Integer | `20` | Items per page (`1` to `200`) |

**Example Request:**
```http
GET /api/v1/wallets/alice/statement?operationTypes=TRANSFER,HOLD_CAPTURE&direction=DEBIT&minAmount=100.00&sortOrder=DESC&page=0&pageSize=10
```

**Success Response (`200 OK`):**
```json
{
  "lines": [
    {
      "lineId": "LL-009",
      "entryId": "JE-44d5e6f7-8901-42ab-cdef-3456789012ab",
      "accountId": "alice:HOLD",
      "direction": "DEBIT",
      "amount": 400.00,
      "balanceAfter": 0.00,
      "operationType": "HOLD_CAPTURE",
      "createdAt": "2026-11-30T15:08:00Z"
    },
    {
      "lineId": "LL-005",
      "entryId": "JE-22b3c4d5-6789-40ab-cdef-1234567890ab",
      "accountId": "alice:AVAILABLE",
      "direction": "DEBIT",
      "amount": 200.00,
      "balanceAfter": 550.00,
      "operationType": "TRANSFER",
      "createdAt": "2026-11-30T15:05:00Z"
    }
  ],
  "page": 0,
  "pageSize": 10,
  "totalElements": 2,
  "totalPages": 1
}
```
*(If `page` is beyond the last available page, the API returns `"lines": []` with accurate `totalElements` and `totalPages` rather than throwing an error.)*

**Possible Errors:**
* `400 Bad Request` (`INVALID_ARGUMENT` / `MALFORMED_REQUEST`) — Negative `page`, `pageSize` outside `1..200`, `fromTime` after `toTime`, `minAmount` greater than `maxAmount`, or invalid enum value.
* `404 Not Found` (`WALLET_NOT_FOUND`) — User does not have a wallet.

---

## 4. Standard Error Format & Status Code Reference

Every error returned by `GlobalExceptionHandler` follows one consistent JSON envelope (`ApiErrorResponse`):

```json
{
  "timestamp": "2026-11-30T15:12:30Z",
  "status": 422,
  "errorCode": "INSUFFICIENT_BALANCE",
  "message": "Insufficient balance in account alice:AVAILABLE: available=150.00, requested=500.00",
  "path": "/api/v1/wallets/alice/withdrawals"
}
```

### Complete Error Code Reference

| HTTP Status | `errorCode` | Triggered By | What the Client Should Do |
| :--- | :--- | :--- | :--- |
| **400 Bad Request** | `VALIDATION_ERROR` | Missing required JSON field, negative/zero amount, or more than 2 decimal places | Fix the request body fields and resend. |
| **400 Bad Request** | `MALFORMED_REQUEST` | Invalid JSON syntax or unrecognized enum/timestamp format | Check JSON structure and enum spellings. |
| **400 Bad Request** | `INVALID_AMOUNT` | Domain check rejected amount (zero, negative, or scale over 2) | Send a valid INR amount (e.g., `100.00`). |
| **400 Bad Request** | `INVALID_OPERATION` | Self-transfer (`fromUserId == toUserId`) or unsupported operation | Ensure sender and receiver are different users. |
| **400 Bad Request** | `INVALID_ARGUMENT` | Invalid pagination or filter bounds (`page` below `0`, `fromTime` after `toTime`) | Correct the query parameters. |
| **404 Not Found** | `WALLET_NOT_FOUND` | Requested `userId` or underlying account does not exist | Create the wallet first or verify `userId`. |
| **404 Not Found** | `HOLD_NOT_FOUND` | Requested `holdId` does not exist | Verify the `holdId` returned by `placeHold`. |
| **409 Conflict** | `WALLET_ALREADY_EXISTS` | Calling `createWallet` for a user who already has one | Use the existing wallet; no action needed. |
| **409 Conflict** | `IDEMPOTENCY_CONFLICT` | Reusing an old `idempotencyKey` with a different amount or user | Generate a fresh `idempotencyKey` for any new transaction. |
| **409 Conflict** | `CONCURRENT_REQUEST` | Another thread is actively processing the exact same `idempotencyKey` | Wait briefly and retry with the same `idempotencyKey`. |
| **409 Conflict** | `INVALID_HOLD_STATE` | Trying to `capture` or `release` a hold that is already `CAPTURED` or `RELEASED` | Do not retry; the hold is already finalized. |
| **422 Unprocessable Entity** | `INSUFFICIENT_BALANCE` | Debit exceeds user's `AVAILABLE` (or `HOLD`) balance | Deposit more funds or reduce the amount. |
| **422 Unprocessable Entity** | `UNBALANCED_JOURNAL` | Internal safety check: `sum(DEBIT) != sum(CREDIT)` | Internal accounting invariant guard; report bug. |
| **423 Locked** | `ACCOUNT_FROZEN` | Target account status is `FROZEN` | Contact support / unfreeze the account before transacting. |
| **500 Internal Server Error** | `INTERNAL_ERROR` | Unexpected runtime failure | Log `traceId` and retry safely using the same `idempotencyKey`. |