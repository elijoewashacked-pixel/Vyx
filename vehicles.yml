package com.apexac.movement;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable movement/context sample for one player at one server tick.
 *
 * <p>{@code clientReportedOnGround} intentionally records the Player API's reported
 * ground flag only. Paper documents Player.isOnGround() as deprecated and client
 * controlled; it must not be treated as authoritative ground truth by checks.</p>
 *
 * <p>Environmental flags describe the player state observed when the listener ran.
 * During PlayerMoveEvent processing, the destination coordinates may be ahead of
 * some entity state fields. Consumers must therefore use these fields as context,
 * not as a perfectly synchronized physics snapshot.</p>
 */
public record MovementStateSnapshot(
        long serverTick,
        long timestampMillis,
        UUID worldId,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        double velocityX,
        double velocityY,
        double velocityZ,
        boolean clientReportedOnGround,
        boolean inWater,
        boolean inLava,
        boolean inPowderedSnow,
        boolean gliding,
        boolean swimming,
        boolean climbing,
        boolean riding,
        boolean sprinting,
        boolean sneaking,
        boolean flying,
        boolean allowFlight,
        boolean riptiding,
        String gameModeName,
        String blockBelowMaterialName,
        boolean recentTeleport,
        boolean recentImpulse
) {
    public MovementStateSnapshot {
        Objects.requireNonNull(worldId, "worldId");
        Objects.requireNonNull(gameModeName, "gameModeName");
        Objects.requireNonNull(blockBelowMaterialName, "blockBelowMaterialName");
    }

    /**
     * A convenience interpretation of the reported flag, not a server-authoritative
     * collision result. Do not use it alone for punishment or movement simulation.
     */
    public boolean isReportedAirborne() {
        return !clientReportedOnGround
                && !inWater
                && !inLava
                && !inPowderedSnow
                && !climbing
                && !riding
                && !gliding
                && !swimming
                && !flying
                && !riptiding;
    }

    public double horizontalSpeedSquared() {
        return (velocityX * velocityX) + (velocityZ * velocityZ);
    }
}
