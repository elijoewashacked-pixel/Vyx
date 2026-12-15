package com.apexac.player;

import org.bukkit.Location;

import java.util.Objects;
import java.util.UUID;

/** Bounded position/rotation history for one online player. */
public final class PlayerSession {
    public record PositionSample(long tick, double x, double y, double z, float yaw, float pitch) {
        public static PositionSample fromLocation(long tick, Location location) {
            Objects.requireNonNull(location, "location");
            return new PositionSample(tick, location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
        }
    }

    private final UUID playerId;
    private volatile String playerName;
    private PositionSample[] ringBuffer;
    private int writeIndex;
    private int size;

    public PlayerSession(UUID playerId, String playerName, int maxSamples) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.playerName = (playerName == null || playerName.isBlank()) ? playerId.toString() : playerName;
        this.ringBuffer = new PositionSample[Math.max(1, maxSamples)];
    }

    public UUID getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) {
        if (playerName != null && !playerName.isBlank()) this.playerName = playerName;
    }
    public synchronized int getCapacity() { return ringBuffer.length; }

    public synchronized void recordSample(PositionSample sample) {
        Objects.requireNonNull(sample, "sample");
        ringBuffer[writeIndex] = sample;
        writeIndex = (writeIndex + 1) % ringBuffer.length;
        if (size < ringBuffer.length) size++;
    }

    public synchronized int getSampleCount() { return size; }

    public synchronized PositionSample getLatestSample() {
        if (size == 0) return null;
        int latestIndex = (writeIndex - 1 + ringBuffer.length) % ringBuffer.length;
        return ringBuffer[latestIndex];
    }

    public synchronized PositionSample[] snapshotSamples() {
        PositionSample[] copy = new PositionSample[size];
        int start = size == ringBuffer.length ? writeIndex : 0;
        for (int i = 0; i < size; i++) copy[i] = ringBuffer[(start + i) % ringBuffer.length];
        return copy;
    }

    public synchronized void resize(int newCapacity) {
        int capacity = Math.max(1, newCapacity);
        if (capacity == ringBuffer.length) return;
        PositionSample[] old = snapshotSamples();
        int keep = Math.min(old.length, capacity);
        PositionSample[] replacement = new PositionSample[capacity];
        System.arraycopy(old, old.length - keep, replacement, 0, keep);
        ringBuffer = replacement;
        size = keep;
        writeIndex = keep % capacity;
    }

    public synchronized void clearSamples() {
        java.util.Arrays.fill(ringBuffer, null);
        writeIndex = 0;
        size = 0;
    }
}
