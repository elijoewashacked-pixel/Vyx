package com.apexac.packet;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Bounded per-player packet telemetry service. Safe to write from PacketEvents network threads. */
public final class PacketObservationService {
    private static final int MAX_TRACKED_PLAYERS = 2048;
    private final Map<UUID, PlayerPacketTracker> trackers = new ConcurrentHashMap<>();
    private final Object creationLock = new Object();
    private final int capacity;

    public PacketObservationService(int capacity) {
        this.capacity = Math.max(32, Math.min(1024, capacity));
    }

    public void record(UUID playerId, PacketSample sample) {
        if (playerId == null || sample == null) return;
        PlayerPacketTracker tracker = trackers.get(playerId);
        if (tracker == null) {
            synchronized (creationLock) {
                tracker = trackers.get(playerId);
                if (tracker == null) {
                    if (trackers.size() >= MAX_TRACKED_PLAYERS) return;
                    tracker = new PlayerPacketTracker(capacity);
                    trackers.put(playerId, tracker);
                }
            }
        }
        tracker.record(sample);
    }

    public PlayerPacketTracker get(UUID playerId) { return playerId == null ? null : trackers.get(playerId); }

    public int processNew(UUID playerId, Consumer<PacketSample> consumer) {
        PlayerPacketTracker tracker = get(playerId);
        return tracker == null ? 0 : tracker.processNew(consumer);
    }

    public int drainNewInto(UUID playerId, PacketSample[] destination) {
        PlayerPacketTracker tracker = get(playerId);
        return tracker == null ? 0 : tracker.drainNewInto(destination);
    }

    public void remove(UUID playerId) {
        if (playerId == null) return;
        PlayerPacketTracker removed = trackers.remove(playerId);
        if (removed != null) removed.clear();
    }

    public void clearAll() {
        trackers.values().forEach(PlayerPacketTracker::clear);
        trackers.clear();
    }

    public int trackedPlayerCount() { return trackers.size(); }
}
