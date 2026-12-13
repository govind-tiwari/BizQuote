# 03 — Framework Capability Audit (`mobile-agent-testers`)

## 1. Target Framework Overview
- **Repository:** `https://github.com/pierridotite/mobile-agent-testers`
- **Architecture:** AI-driven autonomous mobile QA framework built around Claude Code CLI (`.claude/` slash commands/skills), ADB/Android Emulator & iOS Simulator interaction, visual screenshot & UI hierarchy inspection, persona-driven exploratory testing, defect reproduction, build comparison, UX improvement analysis, and optional encrypted artifact reporting in GitHub Actions.

## 2. Environment Capability Audit (This Execution Container)

| Prerequisite / Tool | Required By `mobile-agent-testers` | Status in Container | Evidence / Impact |
| :--- | :--- | :---: | :--- |
| **Android Emulator / KVM** | Live APK install & autonomous UI navigation | **ABSENT** | Cloud build container provides no emulator or KVM device (`BLOCKED`) |
| **ADB (`adb`) & Physical Device** | UIAutomator dumps, taps, logcat, screencap | **ABSENT** | No `adb` binary or attached device (`BLOCKED`) |
| **Claude Code CLI (`claude`) & `ANTHROPIC_API_KEY`** | Autonomous `/explore`, `/reproduce`, `/compare`, `/improve` agent sessions | **ABSENT** | Not installed or authenticated in container (`BLOCKED`) |
| **Maestro CLI** | Deterministic YAML E2E flow execution on device | **ABSENT** | Not installed in container (`BLOCKED`) |
| **Gradle + Android SDK + Robolectric (SDK 36)** | Headless Compose UI, ViewModel, utility & regression tests | **AVAILABLE** | Executed 136/136 tests + `:app:lintDebug` + `compile_applet` |
| **Node.js 22 (`node --test`)** | Serverless payment, entitlement, webhook & Vercel adapter tests | **AVAILABLE** | Executed 36/36 tests + `npm audit` |
| **Firebase CLI + Firestore Emulator** | Local Firestore security rules verification (`firestore.test.js`) | **AVAILABLE** | Executed 8/8 emulator rules tests |

## 3. Capability Mapping: Framework Feature -> BizQuote Utilization

| `mobile-agent-testers` Capability | Applicable to BizQuote? | Execution Status | Concrete Artifact / Replacement |
| :--- | :---: | :--- | :--- |
| **`/explore` (Autonomous Exploratory Testing)** | Yes | **Prepared for CI** (Blocked locally) | `.github/workflows/agent-testers.yml` + `qa-mobile-agent-testers/briefs/explore.md`, `quotation-e2e.md`, `warranty-e2e.md`, `catalog-e2e.md`, `backup-and-profile.md`; supplemented locally by 136 Robolectric Compose/unit tests |
| **`/reproduce` (Targeted Bug Reproduction)** | Yes | **Prepared for CI** + **Executed locally via PoC tests** | `qa-mobile-agent-testers/briefs/reproduce.md` + local pre-fix PoC (`qa-reports/evidence/backend_poc_before_fix.log`) & post-fix regression suites |
| **`/compare` (Build-to-Build Regression Diff)** | Yes | **Prepared for CI** (Blocked locally) | `qa-mobile-agent-testers/briefs/compare.md` |
| **`/improve` (UX & Accessibility Audit)** | Yes | **Prepared for CI** + **Executed locally via static/Compose audit** | `qa-mobile-agent-testers/briefs/improve.md` + `12_ACCESSIBILITY_REPORT.md` |
| **Persona Matrix Testing** | Yes | **Partially Executed Locally (Robolectric) + Full CI Matrix Prepared** | `qa-mobile-agent-testers/personas.yml` (10 personas) + Robolectric qualifiers in `ComprehensiveQaMatrixRobolectricTest.kt` (320dp, 768dp, Dark + 200% font, RTL) |
| **Deterministic Smoke Flows (Maestro)** | Yes | **Authored, Not Executed Locally** | `qa-mobile-agent-testers/maestro/flows/01_auth_and_navigation_smoke.yaml`, `02_customer_product_quotation_flow.yaml` |
| **CI/CD & Encrypted Artifact Upload** | Yes | **Configured & Ready** | `.github/workflows/agent-testers.yml` with `ANTHROPIC_API_KEY`, `REPORT_ENCRYPTION_KEY`, `logcat.txt`, `final_screen.png`, `meminfo.txt` |
| **iOS Simulator / XCUITest** | No | **Not Applicable** | BizQuote is an Android-only Kotlin/Compose codebase |

## 4. Honesty Guarantee
No `mobile-agent-testers` emulator session, ADB screenshot, or Maestro flow was simulated or fabricated in this container. All live-device capabilities are cleanly packaged for GitHub Actions execution and explicitly tracked as `BLOCKED` in `07_TEST_EXECUTION_REPORT.md` and `15_RELEASE_READINESS.md`.
