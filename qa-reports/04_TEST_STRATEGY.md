# 04 — Test Strategy

## 1. Risk-Based QA Pyramid
Because BizQuote handles real business billing documents (GST quotations, tax invoices, warranty certificates), real INR payments (Razorpay), server-enforced subscription quotas, and multi-account user data, testing was structured across five evidence-producing layers:

1. **Layer 1 — Static & Security Source Audit (100% Executed Locally)**
   - Manual line-by-line review of authentication, Firestore access rules, serverless API request parsing, cryptography/HMAC verification, local storage isolation, Android manifest/backup rules, SAF stream handling, and PII logging.
   - Automated Android Lint (`:app:lintDebug`) and Node dependency security audit (`npm --prefix functions audit`).
2. **Layer 2 — Backend Payment, Entitlement & Contract Tests (100% Executed Locally)**
   - `node --test functions/test/*.test.js` covering Razorpay order creation, HMAC signature & webhook verification, idempotency, IST monthly quota resets, 7-day warranty edit rules, Vercel raw-body streaming, DoS payload caps (`413`), and malformed path parameters (`400`).
3. **Layer 3 — Firebase Firestore Security Rules Emulator Tests (100% Executed Locally)**
   - Live local Firestore Emulator running `firestore.test.js` (`@firebase/rules-unit-testing`) verifying cross-user denial, server-only payment/usage collections, client entitlement forgery prevention, strict INR validation, and 7-day warranty edit enforcement.
4. **Layer 4 — Android JVM & Robolectric Jetpack Compose UI Matrix (100% Executed Locally)**
   - `./gradlew :app:testDebugUnitTest` across 16 test classes (136 tests) covering Compose UI rendering under constrained device/accessibility qualifiers (`320dp`, `768dp`, Dark Mode + `2.0x` font scale, RTL), WCAG 2.1 AA contrast computation across all 6 themes + semantic tokens, form validators, PDF full-width layout pagination, backup isolation, bounded stream reads, and JVM performance baselines.
5. **Layer 5 — Autonomous Live-Device E2E (`mobile-agent-testers` in GitHub Actions — Prepared, Blocked in Container)**
   - Full APK install on KVM-accelerated Android API 35 emulators executing `/explore`, `/reproduce`, `/compare`, and `/improve` briefs across 10 personas, plus real-device Play Internal Testing validation for Google OAuth Play App Signing, Razorpay Checkout SDK UI, native Skia PDF export, and WhatsApp sharing.

## 2. Entry & Exit Criteria
- **Repair Policy (User-Approved):** Fix every verified defect with the smallest safe root-cause patch, add targeted regression tests proving the defect cannot recur, and re-run every executable test suite independently.
- **No-Touch Guardrails:** Never alter `applicationId` (`com.aistudio.bizquote.qtxrkp`), `namespace` (`com.example`), signing configs, keystores, or production Firebase data.
- **Release Gate Rule:** Only declare `READY` when both local suites AND live-device/CI E2E gates pass. Because live-device gates cannot run inside this container, release readiness must honestly report `BLOCKED` until `.github/workflows/agent-testers.yml` and physical-device Play track verification complete.
