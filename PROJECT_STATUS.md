# APEX AC — Master Project Status

**Package:** 0.5.0-alpha source candidate  
**Target:** Paper 1.21.11, Java 21, 11 GB total server RAM allocation  
**Overall state:** Core architecture/admin/evidence foundation and seven review-oriented detection checks are present. The planned Phase 3 detection catalogue and production verification remain incomplete.

## Phase summary

| Phase | State | Notes |
|---|---|---|
| 1 — Foundation | Source present; runtime acceptance pending | Normalized project structure, configs, commands and lifecycle. Full Maven/live Paper verification remains required. |
| 2 — Detection Engine | Source present; integration verification pending | Movement/combat/packet telemetry, optional PacketEvents, violation/evidence pipeline, check framework and public API. |
| 3 — Detection Checks | Expanded but partial | Seven concrete review-only checks: reach, autoclicker, noswing, multiaura, wallhit, packet-sanity and timer. Most planned checks remain explicitly deferred. |
| 4 — Mitigation and Administration | Framework present; enforcement intentionally inactive | Alerts, optional Discord, SQLite, commands and punishment configuration. Automatic setbacks/punishments remain disabled by default. |
| 5 — Testing and Release | Partial; not production-signed | Unit tests added; Maven/JUnit, actual Paper/PacketEvents integration, live false-positive tests and performance profiling still required. |

## Concrete checks in this package

1. `reach` — repeated server-confirmed hit distance outliers; does not use Paper `Player#getPing()` for anti-cheat decisions.
2. `autoclicker` — experimental attack-attempt packet cadence heuristic, not a modern combat cooldown verdict.
3. `noswing` — accepted direct PvP hit / arm animation correlation.
4. `multiaura` — narrow multi-target accepted-hit burst, excluding sword/spear/projectile cases.
5. `wallhit` — repeated view-ray / precise block occlusion correlation on direct PvP hits.
6. `packet-sanity` — malformed movement packet values.
7. `timer` — sustained active movement packet rate.

All seven checks are disabled by default and only emit review evidence. No check cancels gameplay or directly punishes. See `docs/IMPLEMENTED_CHECKS.md`, `docs/DEFERRED_CHECKS.md` and `PHASE3_STATUS.md`.

## Verified in this environment

- Java 21 pure-core and Phase 3 helper smoke tests were executed.
- Detection-check sources were syntax-compiled against temporary Bukkit/Paper API stubs; this does not verify the real server API linkage.
- POM XML, YAML resources, plugin descriptor and package structure are checked.
- New Paper ray-trace signatures and Player#getPing limitations were checked against Paper 1.21.11 Javadocs.

## Not verified

- Full Maven `clean verify` and JUnit execution if dependency resolution remains unavailable.
- Full compilation against actual Paper and PacketEvents artifacts.
- Live Paper 1.21.11 startup, PacketEvents behavior, SQLite, Discord, reload and permissions.
- False-positive testing with legitimate clients, competitive PvP and modern spear/vehicle interactions.
- MSPT/heap/GC/allocation profiling.

## Release decision

This is an **alpha source package**, not a production-ready anti-cheat. Do not enable punishments or use these checks as sole ban criteria. Phase 3 is still partial; no claims are made for client-private ESP/freecam state or unimplemented movement/vehicle/spear checks.
