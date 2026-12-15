package com.apexac.movement;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Owns bounded movement trackers and captures Bukkit state only on the primary thread. */
public final class MovementTrackingService {
    private static final int MIN_HISTORY_CAPACITY = 5;
    private static final int MAX_HISTORY_CAPACITY = 500;

    private final Map<UUID, PlayerMovementTracker> trackers = new ConcurrentHashMap<>();
    private volatile int historyCapacity;

    public MovementTrackingService(int historyCapacity) {
        this.historyCapacity = clampHistory(historyCapacity);
    }

    public PlayerMovementTracker getOrCreate(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return trackers.computeIfAbsent(playerId, id -> new PlayerMovementTracker(this.historyCapacity, 8, 8));
    }

    public PlayerMovementTracker get(UUID playerId) {
        return playerId == null ? null : trackers.get(playerId);
    }

    public void remove(UUID playerId) {
        if (playerId == null) return;
        PlayerMovementTracker removed = trackers.remove(playerId);
        if (removed != null) removed.clear();
    }

    public void clearAll() {
        for (PlayerMovementTracker tracker : trackers.values()) tracker.clear();
        trackers.clear();
    }

    public int trackedPlayerCount() { return trackers.size(); }
    public int getHistoryCapacity() { return historyCapacity; }

    /** Keeps existing per-player buffers aligned with config.yml max-history-samples. */
    public void setHistoryCapacity(int requestedCapacity) {
        int safe = clampHistory(requestedCapacity);
        historyCapacity = safe;
        for (PlayerMovementTracker tracker : trackers.values()) tracker.resizeHistory(safe);
    }

    /**
     * Captures a state sample on the primary server thread. overrideToLocation is
     * normally PlayerMoveEvent#getTo(); non-position flags are observed at callback time.
     */
    @SuppressWarnings("deprecation") // Player.isOnGround is retained as an explicitly untrusted client-reported flag.
    public MovementStateSnapshot captureFromPlayer(Player player, long serverTick, Location overrideToLocation) {
        Objects.requireNonNull(player, "player");
        ensurePrimaryThread("captureFromPlayer");

        Location location = overrideToLocation != null ? overrideToLocation : player.getLocation();
        World world = location.getWorld() != null ? location.getWorld() : player.getWorld();
        PlayerMovementTracker tracker = getOrCreate(player.getUniqueId());
        Vector velocity = player.getVelocity();

        int blockX = location.getBlockX();
        int blockY = Math.max(world.getMinHeight(), location.getBlockY() - 1);
        int blockZ = location.getBlockZ();
        Block blockBelow = world.getBlockAt(blockX, blockY, blockZ);

        MovementStateSnapshot snapshot = new MovementStateSnapshot(
                serverTick,
                System.currentTimeMillis(),
                world.getUID(),
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(),
                velocity.getX(), velocity.getY(), velocity.getZ(),
                player.isOnGround(),
                player.isInWater(),
                player.isInLava(),
                player.isInPowderedSnow(),
                player.isGliding(),
                player.isSwimming(),
                player.isClimbing(),
                player.isInsideVehicle(),
                player.isSprinting(),
                player.isSneaking(),
                player.isFlying(),
                player.getAllowFlight(),
                player.isRiptiding(),
                player.getGameMode().name(),
                blockBelow.getType().name(),
                tracker.wasRecentlyTeleported(serverTick, 5),
                tracker.hasActiveImpulse(serverTick, PlayerMovementTracker.DEFAULT_IMPULSE_WINDOW_TICKS)
        );
        tracker.recordSnapshot(snapshot);
        return snapshot;
    }

    public void recordTeleport(UUID playerId, TeleportRecord record) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(record, "record");
        getOrCreate(playerId).recordTeleport(record);
    }

    public void recordImpulse(UUID playerId,
                              ImpulseRecord.ImpulseSource source,
                              long tick,
                              double x,
                              double y,
                              double z) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(source, "source");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        getOrCreate(playerId).recordImpulse(source, tick, System.currentTimeMillis(), x, y, z);
    }

    private static void ensurePrimaryThread(String operation) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("MovementTrackingService." + operation + " must run on the primary server thread.");
        }
    }

    private static int clampHistory(int requested) {
        return Math.max(MIN_HISTORY_CAPACITY, Math.min(MAX_HISTORY_CAPACITY, requested));
    }
}
