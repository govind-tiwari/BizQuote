# Brief: Defect Reproduction & Regression Verification (`reproduce`)

- **App:** BizQuote (`com.aistudio.bizquote.qtxrkp`)
- **Mode:** `reproduce`

## Targets to Verify on Live Emulator
1. **DEF-002 (Cross-Account Backup Isolation):** Verify local 1-tap backup is strictly scoped per signed-in userId and never leaks across Google account switches on the same device.
2. **DEF-004 (Oversized SAF Upload Rejection):** Attempt importing a >5 MB `.ttf` custom font or >10 MB `.json` backup via Storage Access Framework and confirm graceful rejection without OOM crash.
3. **DEF-006 (Logcat PII Redaction):** Trigger a Firestore error while signed in (e.g., toggle airplane mode) and verify `adb logcat -d -s FirestoreError` contains masked email (`f***@domain.com`) and masked UID (`xxxx***yy`), never raw email addresses.
4. **Google Play / AAB Auth Verification:** On Play-distributed builds, verify Google Sign-In opens the Credential Manager account picker (requires Play App Signing SHA-1/SHA-256 registered in Firebase).
