# 13 — Security Report

## 1. Security Architecture Strengths (Verified)
- **Authentication:** Enforces Google Sign-In via Jetpack `CredentialManager` + Firebase Auth; anonymous authentication is not used. Backend endpoints verify Firebase ID tokens via `Authorization: Bearer <idToken>` (`functions/src/httpRouter.js:8-27`).
- **Firestore Zero-Trust Rules (`firestore.rules`, 8/8 Emulator Tests Passing):**
  - Default deny-all rule (`match /{document=**} { allow read, write: if false; }`).
  - Strict owner isolation (`request.auth.uid == userId`) on every user subcollection.
  - Server-authoritative collections (`payments`, `usage_periods`, `warranty_idempotency`) deny client writes completely; `users/{userId}` prevents clients from forging `subscriptionPlan`, `paidQuotationCredits`, or `subscriptionExpiresAtMillis`.
  - 7-day warranty edit window and immutable audit fields enforced both in Firestore rules and in `entitlementService.js`.
- **Payment Cryptography (`functions/src/razorpayCrypto.js` & `paymentService.js`):**
  - Uses constant-time `crypto.timingSafeEqual` for Razorpay checkout signatures and webhook HMAC-SHA256 verification.
  - Pricing is strictly server-computed (`₹100` Monthly Premium / `₹10` per quotation); client-supplied tampered amounts return `400 AMOUNT_MISMATCH`.
  - Webhook event deduplication (`recordWebhookEventIfNew`) and transactional order verification prevent double-granting credits.
- **Permissions & Storage:** Only `INTERNET` permission requested; zero broad storage permissions; `FileProvider` is `exported="false"` and scoped solely to `cacheDir/quotations/`.

## 2. Security Vulnerabilities Found & Remediated

| Finding | Severity | Location | Remediation & Verification |
| :--- | :---: | :--- | :--- |
| **DEF-002: Cross-Account Local Backup Exposure & Plaintext PIN Export** | **High** | `DataBackupHelper.kt`, `DataBackupCenterComponents.kt` | Scoped internal backups to `filesDir/backups/<sanitizedUserId>/`, deleted legacy unscoped files on export, keyed Compose state on `userId`, and stopped exporting `passwordPin` in JSON backups. Verified in `ComprehensiveQaMatrixRobolectricTest`. |
| **DEF-003: Unbounded Serverless Body Read (DoS)** | **High** | `functions/api/[...path].mjs` | Added `MAX_REQUEST_BODY_BYTES = 1 MiB` streaming cap returning `413 PAYLOAD_TOO_LARGE` before auth/HMAC processing. Verified in `functions/test/securityAndContract.test.js`. |
| **DEF-004: Unbounded SAF Upload Stream Reads** | **Medium** | `DataBackupHelper.kt`, `UserPreferencesStore.kt` | Enforced streaming byte limits (`10 MB` backups / `5 MB` fonts) via `readStreamWithLimit` even when `OpenableColumns.SIZE` is omitted. Verified in `ComprehensiveQaMatrixRobolectricTest`. |
| **DEF-005: Uncaught `URIError` on Malformed Path Encoding** | **Medium** | `functions/src/httpRouter.js` | Added `safeDecodePathParam` returning `400 INVALID_PATH_PARAMETER` instead of `500`. Verified in `functions/test/securityAndContract.test.js`. |
| **DEF-006: Raw PII in Logcat & Unconfigured Auto-Backup Rules** | **Medium** | `FirestoreErrorHandler.kt`, `backup_rules.xml`, `data_extraction_rules.xml` | Masked emails and UIDs before `Log.e`; excluded `backups/`, `database/`, and `sharedpref/` from cloud auto-backup and `backups/` from device transfer. Verified in unit tests & `:app:lintDebug`. |

## 3. Residual / Non-Blocking Security Advisories & Observations
- **SEC-RES-01 (Moderate Transitive Dependency — `functions/`):** `npm --prefix functions audit` (`qa-reports/evidence/functions_npm_audit.log`) reports 8 moderate advisories all stemming from transitive `uuid < 11.1.1` (`GHSA-w5hq-g745-h8pq`, missing buffer bounds check in `uuid.v3/v5/v6` when custom `buf` is supplied) pulled by `firebase-admin@13.7.0`. **Exploitability Assessment:** BizQuote does not invoke `uuid` v3/v5/v6 with caller-controlled buffers; upgrading requires a breaking major bump to `firebase-admin@14.x`. Recommended as a scheduled maintenance upgrade (`IMP-SEC-01`).
- **SEC-RES-02 (CORS Policy on Serverless API):** `functions/api/[...path].mjs:82` sets `Access-Control-Allow-Origin: *`. Because BizQuote authenticates exclusively via `Authorization: Bearer <Firebase ID Token>` (no cookies/session credentials) and is consumed by a native Android client, wildcard CORS does not introduce CSRF risk; however, if a web client is added later, restrict origins explicitly.
- **SEC-RES-03 (No Hardcoded Secrets):** Verified zero hardcoded Razorpay secrets, Firebase service accounts, or API keys in tracked source files. Secrets remain externalized via environment variables / `BuildConfig`.
