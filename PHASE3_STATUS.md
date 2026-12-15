# Phase 3 — Detection Checks Status (0.5.0-alpha)

**Status: expanded but still partial.** Seven real checks are registered. The remainder are deferred in `docs/DEFERRED_CHECKS.md`. The project is not production-ready.

## Concrete registered checks

1. `reach` — repeated server-confirmed direct-hit AABB distance outliers; no `getPing()` allowance.
2. `autoclicker` — narrow PacketEvents attack-attempt cadence heuristic; review-only.
3. `noswing` — accepted PvP hit / arm animation correlation with bounded two-tick ordering tolerance.
4. `multiaura` — three distinct accepted PvP targets within two server ticks, with sword/spear/mace/projectile exclusions.
5. `wallhit` — repeated direct PvP hits where the current view ray intersects the target but a precise block ray trace finds an occluding block first.
6. `packet-sanity` — malformed movement packet validation.
7. `timer` — sustained active movement-packet rate heuristic over a bounded five-second window.

All checks are disabled by default, emit review evidence only, and do not cancel packets, alter movement, or punish players.

## Defensive validation specification

See `docs/PHASE3_TEST_PLAN.md` for the exact positive fixtures, legitimate-negative controls, observability limits and acceptance requirements for implemented and deferred categories. `docs/PHASE3_OBSERVABILITY.md` explains why client-only block ESP and private crosshair/TriggerBot state cannot be read directly by a server. Modern 1.21.11 attack attempts must be distinguished from accepted hits; raw 1.8-style CPS is not a reliable modern-PvP verdict.

## Required test cases

- Reach: normal 3-block-range attacks; target AABB edge; high latency/jitter; target moving toward/away; spear Jab; projectile; vehicle; attack range attribute changes.
- AutoClicker: varied click attempts, regular attempts, high attempted CPS with no accepted hits, normal modern cooldown-limited hits, packet bursts after network delay.
- NoSwing: normal attack+animation packets in either callback order; missing animations; delayed animation; spear Jab; projectile; sweeping/area hits.
- MultiAura: three non-area direct PvP hits in one/two ticks; sword sweep; spear multi-hit; duplicate target IDs; multiple ticks; target churn.
- WallHit: unobstructed target; full solid block; glass; leaves/tall grass; slabs/stairs/fences; edge-of-AABB view; target or attacker moving during event processing.
- Timer: sustained 20 packets/s; sustained 30 packets/s; 1-second burst followed by normal rate; packet gaps; jitter and server scheduling delays.
- Packet sanity: finite normal coordinates/rotation; NaN/infinity; invalid pitch; large but legal world coordinates.

## Not implemented

KillAura, AimAssist, Aimbot, TriggerBot, Hitbox, Criticals, AutoBlock, velocity/antiknockback, backtrack/fakelag/pingspoof, movement physics checks, vehicle checks, full spear validation and server-observable freecam checks remain deferred.

## Acceptance gate

Phase 3 cannot be marked complete until every planned category has defensible detection logic, unit tests, real Paper/PacketEvents compilation, controlled legitimate-player test cases and false-positive validation. No production punishments should be enabled during this work.
