# Security Summary

During the full quality and security review of BizQuote (Android client, Firestore security rules, and Node.js payment/entitlement backend), five security and privacy issues were identified, fixed at their root cause, and locked down with automated regression tests:

1. **Isolated Per-Account Local Backups & Removed Plaintext PIN Export (High):**
   - Previously, the 1-tap device backup (`BizQuote_Latest_Backup.json`) was saved to a shared internal folder regardless of which Google account was signed in, meaning a second user signing into the same device could view and restore the previous user's business data. Exported JSON backups also included `businessProfile.passwordPin` in plaintext.
   - **Fix:** Internal device backups are now stored strictly under a per-account directory (`filesDir/backups/<userId>/`), legacy shared copies are deleted on export, Backup Center UI state resets when the signed-in user changes, and `passwordPin` is omitted from backup exports.
2. **Added 1 MiB Request Body Cap on Serverless API Endpoints (High):**
   - Because the Vercel serverless adapter disables built-in body parsing to verify exact raw Razorpay webhook bytes, streaming request reads previously had no size limit before authentication or signature checks, creating a memory-exhaustion risk.
   - **Fix:** Enforced a strict `1 MiB` (`MAX_REQUEST_BODY_BYTES`) streaming body cap in `functions/api/[...path].mjs` that immediately rejects oversized requests with HTTP `413 PAYLOAD_TOO_LARGE`.
3. **Bounded Storage Access Framework Upload Reads (Medium):**
   - When an Android file provider omits file size metadata (`OpenableColumns.SIZE == null`), backup and custom font imports previously read entire streams into memory without enforcing the 10 MB / 5 MB limits.
   - **Fix:** Both `DataBackupHelper` and `UserPreferencesStore` now read streams through a bounded helper (`readStreamWithLimit`) that aborts immediately if the byte cap is exceeded.
4. **Hardened URL Path Decoding on Backend API (Medium):**
   - Malformed percent-encoded path parameters on `/api/payment-status/:orderId` and `/api/warranties/:id` previously threw an unhandled `URIError` (HTTP `500`).
   - **Fix:** Added safe path decoding returning HTTP `400 INVALID_PATH_PARAMETER`.
5. **Redacted PII in Error Logs & Hardened Android Auto-Backup Rules (Medium):**
   - `FirestoreErrorHandler` previously wrote raw user email addresses and full user IDs to Android Logcat, and the Android backup XML rules were still default templates.
   - **Fix:** Masked emails (`f***@domain.com`) and user IDs (`uid_***99`) in log output, and explicitly excluded internal `backups/`, local databases, and SharedPreferences from Android cloud auto-backup and local backup files from device transfers.

**Additional Verified Protections:**
- Firestore security rules (`firestore.rules`) passed all **8 / 8** local emulator tests confirming per-user isolation, server-only payment/usage writes, and entitlement forgery prevention.
- A dependency audit of `functions/` flagged a moderate transitive advisory in `uuid < 11.1.1` pulled by `firebase-admin@13.x`; BizQuote does not call the affected `uuid` buffer APIs, and upgrading `firebase-admin` to v14 is noted as a non-blocking follow-up task.

---

## PoC Verification

All fixes were verified with automated reproduction and regression tests:

1. **Oversized Serverless Payload Rejection (HTTP 413):**
   - *Before fix:* Running `node --test functions/test/securityAndContract.test.js` (`qa-reports/evidence/backend_poc_before_fix.log`) confirmed `MAX_REQUEST_BODY_BYTES` was absent and streams had no size cap.
   - *After fix:* Streaming a `1 MiB + 1 KiB` payload to `POST /api/create-order` returns HTTP `413` with `{ error: { code: "PAYLOAD_TOO_LARGE" } }` (`qa-reports/evidence/backend_tests_final.log`, test 32).
2. **Malformed URL Path Parameter Rejection (HTTP 400 vs 500):**
   - *Before fix:* Requesting `GET /api/payment-status/%E0%A4%A` returned HTTP `500` (`backend_poc_before_fix.log`, subtest 3).
   - *After fix:* `GET /api/payment-status/%E0%A4%A`, `GET /api/warranties/%ZZ`, and `PATCH /api/warranties/%ZZ` all return HTTP `400` with `INVALID_PATH_PARAMETER` (`backend_tests_final.log`, test 31).
3. **Cross-Account Local Backup Isolation & Plaintext PIN Omission:**
   - *After fix:* `ComprehensiveQaMatrixRobolectricTest` exports a local backup for `uid_alice_001` with `passwordPin = "5193"` and confirms: (a) neither `passwordPin` nor `"5193"` appears in exported JSON, (b) `uid_bob_002` and blank UIDs cannot detect or read Alice's backup, and (c) switching `DataBackupAndCloudSectionCard` from Alice to Bob immediately hides Alice's 1-tap restore button (`android_unit_tests_summary.txt`, `136/136` pass).
4. **Bounded Upload Stream Enforcement:**
   - *After fix:* `ComprehensiveQaMatrixRobolectricTest` feeds `5 MB + 1 byte` into `DataBackupHelper.readStreamWithLimit` and confirms immediate `IllegalArgumentException("Font file is too large (max 5 MB).")` without reading further.
5. **Logcat PII Redaction & Backup Rules Validation:**
   - *After fix:* `ComprehensiveQaMatrixRobolectricTest` verifies `maskEmailForLogs("founder@bizquote.in") == "f***@bizquote.in"` and `maskUidForLogs("uid_abcdef123499") == "uid_***99"`; `:app:lintDebug` validates `backup_rules.xml` and `data_extraction_rules.xml` with `0` errors.
6. **Firestore Rules Isolation & Anti-Forgery:**
   - Verified via live Firestore Emulator (`firebase emulators:exec ... node --test firestore.test.js`): **8 / 8 passed** (`qa-reports/evidence/firestore_rules_final.log`).
