# Phase 4 — Mitigation and Administration Status

**Status: review/admin infrastructure implemented; automated gameplay enforcement is deliberately inactive.**

## Batch 19 — Mitigation

- Mitigation policy and configuration flags exist.
- No automatic setback, packet cancellation, or damage correction is wired to detection signals.
- This remains non-operative until movement simulation and false-positive validation exist.

## Batch 20 — Alerts and staff tools

- `/apexac checks`, `/apexac evidence`, `/apexac report`, `/apexac alerts`, `/apexac info`, `/apexac reload`, and `/apexac debug`.
- Permission-gated command execution and tab completion.
- Staff alerts are disabled by default and use a per-player cooldown and minute cap.
- Optional Discord webhooks are asynchronous, HTTPS/host restricted, payload escaped, and configured to suppress Discord mentions.

## Batch 21 — Punishment system

- Configurable console command dispatcher with confidence, total VL, distinct-check and cooldown gates.
- Disabled by default (`enabled: false`, `mode: REVIEW`, no default commands).
- The current build should not be configured to auto-ban/kick until checks have been independently validated.

## Batch 22 — Integrations and API

- SQLite evidence persistence with a bounded single-writer executor and retention cleanup.
- Optional PacketEvents bridge.
- Optional Discord webhook delivery.
- `ApexAcAPI` registered through Bukkit `ServicesManager`, exposing snapshots, evidence, custom check registration and signal submission.

Database and PacketEvents initialization changes require a full server restart; YAML reload refreshes check toggles/history/violation decay settings only.
