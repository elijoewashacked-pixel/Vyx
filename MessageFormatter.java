package com.apexac.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Bounded per-player combat telemetry. It does not cancel attacks or infer cheating. */
public final class CombatTrackingService {
    private static final int DEFAULT_CAPACITY = 256;
    private final Map<UUID, PlayerCombatTracker> trackers = new ConcurrentHashMap<>();
    private final int capacity;

    public CombatTrackingService() { this(DEFAULT_CAPACITY); }

    public CombatTrackingService(int capacity) {
        this.capacity = Math.max(16, Math.min(512, capacity));
    }

    public PlayerCombatTracker getOrCreate(UUID playerId) {
        if (playerId == null) throw new IllegalArgumentException("playerId");
        return trackers.computeIfAbsent(playerId, ignored -> new PlayerCombatTracker(capacity));
    }

    public PlayerCombatTracker get(UUID playerId) { return playerId == null ? null : trackers.get(playerId); }

    public void record(UUID playerId, CombatAction action) {
        if (playerId == null || action == null) return;
        getOrCreate(playerId).record(action);
    }

    public void remove(UUID playerId) {
        if (playerId == null) return;
        PlayerCombatTracker removed = trackers.remove(playerId);
        if (removed != null) removed.clear();
    }

    public void clearAll() {
        trackers.values().forEach(PlayerCombatTracker::clear);
        trackers.clear();
    }

    public int trackedPlayerCount() { return trackers.size(); }
}
