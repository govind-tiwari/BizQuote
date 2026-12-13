# BizQuote — `mobile-agent-testers` Integration Package

This folder contains the ready-to-run configuration, persona matrix, exploratory/regression briefs, and starter Maestro flows for executing [`pierridotite/mobile-agent-testers`](https://github.com/pierridotite/mobile-agent-testers) against **BizQuote** (`com.aistudio.bizquote.qtxrkp`).

## Execution Status Honesty Notice

- **Container Status (`BLOCKED` for live device runs):** The cloud build container where QA reports were generated has **no Android Emulator, no KVM/ADB device, no Maestro CLI, and no Claude Code CLI (`claude`) / `ANTHROPIC_API_KEY`**. Therefore, live interactive agent runs were **not** executed inside this container.
- **GitHub Actions Status (`READY TO RUN`):** `.github/workflows/agent-testers.yml` is wired for GitHub-hosted Ubuntu runners with KVM Android Emulators and fast JVM/Node pre-checks.

## Required GitHub Repository Secrets

Configure these under **Settings -> Secrets and variables -> Actions**:

| Secret | Required? | Purpose |
| :--- | :---: | :--- |
| `ANTHROPIC_API_KEY` | Yes | Authenticates Claude Code CLI used by `mobile-agent-testers` |
| `REPORT_ENCRYPTION_KEY` | Optional | Encrypts uploaded QA artifacts if `mobile-agent-testers` report encryption is enabled |

## Triggering Live Emulator QA in GitHub Actions

1. Push this branch to GitHub.
2. Open **Actions -> BizQuote Mobile Agent Testers QA -> Run workflow**.
3. Choose:
   - `mode`: `explore`, `reproduce`, `compare`, or `improve`
   - `brief`: e.g. `explore.md`, `quotation-e2e.md`, `warranty-e2e.md`, `catalog-e2e.md`, `backup-and-profile.md`
   - `persona`: any persona defined in `personas.yml`
4. Inspect uploaded artifacts (`agent_transcript.md`, `logcat.txt`, `final_screen.png`, `meminfo.txt`).

## Contents

- `personas.yml` — 10 device, accessibility, network, and subscription-tier personas
- `briefs/` — 8 targeted `mobile-agent-testers` mission briefs (`explore.md`, `quotation-e2e.md`, `warranty-e2e.md`, `catalog-e2e.md`, `backup-and-profile.md`, `reproduce.md`, `compare.md`, `improve.md`)
- `maestro/flows/` — Starter deterministic YAML flows (authored for CI/local workstation execution; **not executed in container**)
