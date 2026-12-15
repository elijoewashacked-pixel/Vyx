package com.apexac.movement;

import java.util.Objects;

/**
 * An externally applied motion vector with a bounded tick lifetime.
 *
 * <p>For KNOCKBACK and EXPLOSION, vectorX/Y/Z are the knockback vector supplied by
 * Paper's EntityKnockbackEvent. For VELOCITY_EVENT, they are the velocity vector
 * that PlayerVelocityEvent says will be sent to the player (an assigned velocity,
 * not necessarily an additive delta).</p>
 */
public record ImpulseRecord(
        ImpulseSource source,
        long appliedTick,
        long appliedMillis,
        double vectorX,
        double vectorY,
        double vectorZ,
        long expiresAtTick
) {
    public enum ImpulseSource {
        KNOCKBACK,
        EXPLOSION,
        VELOCITY_EVENT,
        UNKNOWN
    }

    public ImpulseRecord {
        Objects.requireNonNull(source, "source");
        if (!Double.isFinite(vectorX) || !Double.isFinite(vectorY) || !Double.isFinite(vectorZ)) {
            throw new IllegalArgumentException("Impulse vectors must be finite");
        }
        if (expiresAtTick < appliedTick) {
            throw new IllegalArgumentException("expiresAtTick must not precede appliedTick");
        }
    }

    public boolean isActiveAt(long currentTick) {
        return currentTick >= appliedTick && currentTick <= expiresAtTick;
    }
}
