# 08 — Defect Report

## Summary Counts
- **Total Verified Defects Found:** **7** (`3 High`, `3 Medium`, `1 Low`, `0 Critical`)
- **Fixed & Independently Re-Verified:** **7 / 7**
- **Open Locally Verifiable Defects:** **0**

---

### DEF-001 — API Contract Regression: Unexpected `serverTimingMs` Injected Into Health & Webhook Payloads
- **Severity:** High | **Category:** Functional / API Contract | **Status:** **FIXED & VERIFIED**
- **Location:** `functions/src/httpRouter.js:29-47, 104, 328`
- **Evidence (Before Fix):** `qa-reports/evidence/backend_tests_baseline.log` (`30/32` pass, `2` fail at `functions/test/vercelAdapter.test.js:102` and `249`) and `qa-reports/evidence/backend_poc_before_fix.log`.
- **Observed Behavior:** `GET /api/health` returned `{ ok: true, service: "bizquote-razorpay-payments", serverTimingMs: 0 }` instead of `{ ok: true, service: "bizquote-razorpay-payments" }`, and `POST /api/razorpay-webhook` injected `serverTimingMs` into webhook acknowledgments.
- **Expected Behavior:** Emit `X-Response-Time-Ms` HTTP header on timed endpoints while preserving exact JSON response contracts on `/api/health` and `/api/razorpay-webhook`, and include `serverTimingMs` in JSON body only on payment latency endpoints (`/api/create-order`, `/api/verify-payment`, `/api/payment-status/:orderId`).

---

### DEF-002 — Cross-Account Local Backup Leakage & Plaintext PIN Export
- **Severity:** High | **Category:** Security & Privacy | **Status:** **FIXED & VERIFIED**
- **Location:** `app/src/main/java/com/example/util/DataBackupHelper.kt:89, 439-442, 558-578` and `app/src/main/java/com/example/ui/screens/DataBackupCenterComponents.kt:178-181, 373, 484`
- **Observed Behavior:**
  1. `exportBackupToLocalStorage` wrote the 1-tap restore copy to a single global path (`filesDir/backups/BizQuote_Latest_Backup.json`) without scoping by `userId`. Switching accounts on a shared device allowed User B to view and 1-tap restore User A's entire business workspace.
  2. `serializeWorkspaceToJson` wrote `businessProfile.passwordPin` in plaintext into exported JSON backups (including copies saved to public `Downloads/BizQuote/`).
- **Expected Behavior:** Strictly scope internal local backups under `filesDir/backups/<sanitizedUserId>/BizQuote_Latest_Backup.json`, reset Compose backup state on `userId` change, delete legacy unscoped copies on export, and never serialize `passwordPin` into JSON backup files.

---

### DEF-003 — Unbounded Serverless Request Body Buffering (Memory Exhaustion DoS)
- **Severity:** High | **Category:** Security / Availability | **Status:** **FIXED & VERIFIED**
- **Location:** `functions/api/[...path].mjs:52-71, 232`
- **Evidence (Before Fix):** `qa-reports/evidence/backend_poc_before_fix.log` (subtest 4 failed: `MAX_REQUEST_BODY_BYTES` undefined; `readRawBody` buffered unlimited chunks before auth or HMAC checks).
- **Observed Behavior:** With `config.api.bodyParser = false` (required for raw webhook HMAC bytes), `readRawBody(req)` concatenated arbitrarily large request streams into RAM with no size limit.
- **Expected Behavior:** Enforce a strict `1 MiB` (`MAX_REQUEST_BODY_BYTES = 1048576`) streaming cap and return HTTP `413 PAYLOAD_TOO_LARGE` cleanly before parsing or invoking downstream handlers.

---

### DEF-004 — Unbounded SAF Stream Reads Bypassing 5 MB / 10 MB Upload Caps
- **Severity:** Medium | **Category:** Stability / Security | **Status:** **FIXED & VERIFIED**
- **Location:** `app/src/main/java/com/example/util/DataBackupHelper.kt:546-548` and `app/src/main/java/com/example/data/UserPreferencesStore.kt:309-311`
- **Observed Behavior:** When an Android Storage Access Framework document provider omits `OpenableColumns.SIZE` (`sizeBytes == null`), pre-checks passed and `.readText()` / `.readBytes()` read unbounded streams into JVM heap, bypassing `MAX_BACKUP_FILE_BYTES` (10 MB) and `MAX_FONT_FILE_BYTES` (5 MB) and risking `OutOfMemoryError`.
- **Expected Behavior:** Read SAF input streams through a bounded reader (`DataBackupHelper.readStreamWithLimit`) that aborts immediately with a clear `IllegalArgumentException` if bytes read exceed the configured limit.

---

### DEF-005 — Malformed URL Percent-Encoding Causes Unhandled HTTP 500 `URIError`
- **Severity:** Medium | **Category:** Backend Input Handling | **Status:** **FIXED & VERIFIED**
- **Location:** `functions/src/httpRouter.js:205, 226, 292`
- **Evidence (Before Fix):** `qa-reports/evidence/backend_poc_before_fix.log` (subtest 3 failed: `GET /api/payment-status/%E0%A4%A` returned `500` instead of `400`).
- **Observed Behavior:** Raw `decodeURIComponent(...)` calls threw `URIError` on malformed percent-encoded path segments, falling into the catch-all 500 handler.
- **Expected Behavior:** Validate and decode path parameters via `safeDecodePathParam`, returning HTTP `400 INVALID_PATH_PARAMETER`.

---

### DEF-006 — Raw User Email & Full UID Logged to Logcat + Unconfigured Android Auto-Backup Rules
- **Severity:** Medium | **Category:** Privacy & Platform Security | **Status:** **FIXED & VERIFIED**
- **Location:** `app/src/main/java/com/example/data/FirestoreErrorHandler.kt:28-51`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- **Observed Behavior:**
  1. `FirestoreErrorHandler` logged raw `currentUser.email`, `provider.email`, and full `currentUser.uid` via `Log.e("FirestoreError", ...)` in all builds (including release).
  2. `backup_rules.xml` and `data_extraction_rules.xml` contained only commented-out template stubs while `android:allowBackup="true"`, allowing internal backup files and SharedPreferences to be swept into Android Auto Backup.
- **Expected Behavior:** Mask emails (`f***@domain.com`) and UIDs (`uid_***99`) in error logs, and explicitly exclude `backups/`, `database`, and `sharedpref` domains from cloud auto-backup and `backups/` from device transfer.

---

### DEF-007 — Redundant `android:label` on `MainActivity`
- **Severity:** Low | **Category:** Build / Manifest Hygiene | **Status:** **FIXED & VERIFIED**
- **Location:** `app/src/main/AndroidManifest.xml:29`
- **Evidence (Before Fix):** `qa-reports/evidence/android_lint_overview.txt` (`1 warning RedundantLabel`).
- **Observed Behavior:** `<activity android:name=".MainActivity">` duplicated `android:label="@string/app_name"` already declared on `<application>`.
- **Expected Behavior:** Inherit `android:label` from `<application>`, eliminating the lint warning.
