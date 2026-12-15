# Phase 2 — Detection Engine Status

**Status: Batches 5–9 source implementation present; full integration/build verification pending.**

## Batch 5 — Movement Tracking Engine

- Bounded per-player movement snapshot, impulse and teleport ring buffers.
- World UUIDs included in movement/teleport records.
- Client-reported ground flag is stored as untrusted telemetry only.
- Paper `EntityKnockbackEvent` and `PlayerVelocityEvent` are tracked as distinct sources.
- Teleport is recorded explicitly; plugin/unknown teleports are not assumed to be APEX setbacks.
- Destination state is sampled on the next server task after teleports to avoid combining old-world state flags with destination coordinates.
- History capacity follows the bounded config setting and resizes existing sessions.

## Batch 6 — Combat Tracking Engine

- Bounded combat action histories.
- Records arm swings, entity interactions, confirmed hits, projectile launches, consumptions and hotbar changes.
- Confirmed-hit events are dispatched to registered check instances; telemetry does not modify gameplay.

## Batch 7 — Packet Integration

- Optional PacketEvents bridge.
- Captures client movement and interact-entity attack observations.
- Packet callback records primitive snapshots only; Bukkit-facing checks consume them on the primary thread.
- A reusable drain buffer avoids per-player per-tick batch array allocations.
- Unrelated packet types are ignored.
- No packet is cancelled, rewritten or delayed.

## Batch 8 — Violation and Evidence Engine

- Bounded score maps and recent signal buffers.
- Configurable half-life decay.
- Bounded in-memory evidence ring/deque.
- SQLite persistence uses one bounded worker queue and retention cleanup.
- Persistence failures fall back to memory-only behavior; they do not block the server thread.

## Batch 9 — Detection Framework

- `DetectionCheck`, `AbstractDetectionCheck`, `CheckManager`, `CheckBootstrap`.
- Registration of only concrete checks actually implemented.
- Category/master switches, individual switches, quit cleanup and signal pipeline.
- External custom-check registration through `ApexAcAPI`.

## Limits

- No general-purpose movement simulator, combat rewind system, or comprehensive packet timing model is included.
- PacketEvents runtime compatibility and full Paper compile have not been tested in this environment.
- The full Maven/JUnit build and Paper startup test remain outstanding.
