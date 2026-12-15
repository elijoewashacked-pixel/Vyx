package com.apexac.movement;

import java.util.Objects;

/** Fixed-capacity per-player histories. All access is synchronized for safe snapshots. */
public final class PlayerMovementTracker {
    public static final int DEFAULT_IMPULSE_WINDOW_TICKS = 10;
    private static final int MAX_HISTORY_CAPACITY = 500;
    private static final int MAX_EVENT_CAPACITY = 64;

    private MovementStateSnapshot[] historyBuffer;
    private int historyWriteIndex;
    private int historySize;

    private final ImpulseRecord[] impulseBuffer;
    private int impulseWriteIndex;
    private int impulseSize;

    private final TeleportRecord[] teleportBuffer;
    private int teleportWriteIndex;
    private int teleportSize;

    public PlayerMovementTracker() {
        this(40, 8, 8);
    }

    public PlayerMovementTracker(int historyCapacity, int impulseCapacity, int teleportCapacity) {
        this.historyBuffer = new MovementStateSnapshot[clamp(historyCapacity, 1, MAX_HISTORY_CAPACITY)];
        this.impulseBuffer = new ImpulseRecord[clamp(impulseCapacity, 1, MAX_EVENT_CAPACITY)];
        this.teleportBuffer = new TeleportRecord[clamp(teleportCapacity, 1, MAX_EVENT_CAPACITY)];
    }

    public synchronized void recordSnapshot(MovementStateSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        historyBuffer[historyWriteIndex] = snapshot;
        historyWriteIndex = (historyWriteIndex + 1) % historyBuffer.length;
        if (historySize < historyBuffer.length) historySize++;
    }

    public synchronized MovementStateSnapshot getLatestSnapshot() {
        if (historySize == 0) return null;
        return historyBuffer[(historyWriteIndex - 1 + historyBuffer.length) % historyBuffer.length];
    }

    public synchronized MovementStateSnapshot getPreviousSnapshot() {
        if (historySize < 2) return null;
        return historyBuffer[(historyWriteIndex - 2 + historyBuffer.length * 2) % historyBuffer.length];
    }

    public synchronized int getHistorySize() { return historySize; }
    public synchronized int getHistoryCapacity() { return historyBuffer.length; }

    public synchronized MovementStateSnapshot[] snapshotHistory() {
        MovementStateSnapshot[] copy = new MovementStateSnapshot[historySize];
        int start = historySize == historyBuffer.length ? historyWriteIndex : 0;
        for (int i = 0; i < historySize; i++) {
            copy[i] = historyBuffer[(start + i) % historyBuffer.length];
        }
        return copy;
    }

    /** Resizes history while retaining the newest samples in chronological order. */
    public synchronized void resizeHistory(int requestedCapacity) {
        int capacity = clamp(requestedCapacity, 1, MAX_HISTORY_CAPACITY);
        if (capacity == historyBuffer.length) return;
        MovementStateSnapshot[] old = snapshotHistory();
        int keep = Math.min(old.length, capacity);
        MovementStateSnapshot[] replacement = new MovementStateSnapshot[capacity];
        System.arraycopy(old, old.length - keep, replacement, 0, keep);
        historyBuffer = replacement;
        historySize = keep;
        historyWriteIndex = keep % capacity;
    }

    public synchronized void recordImpulse(ImpulseRecord.ImpulseSource source,
                                           long tick,
                                           long millis,
                                           double x,
                                           double y,
                                           double z) {
        recordImpulse(source, tick, millis, x, y, z, DEFAULT_IMPULSE_WINDOW_TICKS);
    }

    public synchronized void recordImpulse(ImpulseRecord.ImpulseSource source,
                                           long tick,
                                           long millis,
                                           double x,
                                           double y,
                                           double z,
                                           int lifetimeTicks) {
        Objects.requireNonNull(source, "source");
        long lifetime = Math.max(0, lifetimeTicks);
        long expiry = tick > Long.MAX_VALUE - lifetime ? Long.MAX_VALUE : tick + lifetime;
        impulseBuffer[impulseWriteIndex] = new ImpulseRecord(source, tick, millis, x, y, z, expiry);
        impulseWriteIndex = (impulseWriteIndex + 1) % impulseBuffer.length;
        if (impulseSize < impulseBuffer.length) impulseSize++;
    }

    public synchronized boolean hasActiveImpulse(long currentTick, int maxAgeTicks) {
        int ageLimit = Math.max(0, maxAgeTicks);
        for (int i = 0; i < impulseSize; i++) {
            int index = (impulseWriteIndex - 1 - i + impulseBuffer.length * 2) % impulseBuffer.length;
            ImpulseRecord record = impulseBuffer[index];
            if (record == null || !record.isActiveAt(currentTick)) continue;
            long age = currentTick - record.appliedTick();
            if (age >= 0 && age <= ageLimit) return true;
        }
        return false;
    }

    public synchronized ImpulseRecord[] snapshotImpulses() {
        ImpulseRecord[] copy = new ImpulseRecord[impulseSize];
        int start = impulseSize == impulseBuffer.length ? impulseWriteIndex : 0;
        for (int i = 0; i < impulseSize; i++) {
            copy[i] = impulseBuffer[(start + i) % impulseBuffer.length];
        }
        return copy;
    }

    public synchronized void recordTeleport(TeleportRecord record) {
        Objects.requireNonNull(record, "record");
        teleportBuffer[teleportWriteIndex] = record;
        teleportWriteIndex = (teleportWriteIndex + 1) % teleportBuffer.length;
        if (teleportSize < teleportBuffer.length) teleportSize++;
    }

    public synchronized TeleportRecord getLatestTeleport() {
        if (teleportSize == 0) return null;
        return teleportBuffer[(teleportWriteIndex - 1 + teleportBuffer.length) % teleportBuffer.length];
    }

    public synchronized TeleportRecord[] snapshotTeleports() {
        TeleportRecord[] copy = new TeleportRecord[teleportSize];
        int start = teleportSize == teleportBuffer.length ? teleportWriteIndex : 0;
        for (int i = 0; i < teleportSize; i++) {
            copy[i] = teleportBuffer[(start + i) % teleportBuffer.length];
        }
        return copy;
    }

    public synchronized boolean wasRecentlyTeleported(long currentTick, int windowTicks) {
        TeleportRecord latest = getLatestTeleport();
        if (latest == null || currentTick < latest.tick()) return false;
        return currentTick - latest.tick() <= Math.max(0, windowTicks);
    }

    public synchronized void clear() {
        java.util.Arrays.fill(historyBuffer, null);
        java.util.Arrays.fill(impulseBuffer, null);
        java.util.Arrays.fill(teleportBuffer, null);
        historyWriteIndex = historySize = 0;
        impulseWriteIndex = impulseSize = 0;
        teleportWriteIndex = teleportSize = 0;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
