package com.apexac.combat;

import java.util.UUID;

/** Immutable server/packet-observed combat action. Null target is valid for swings and uses. */
public record CombatAction(
        CombatActionType type,
        long serverTick,
        long timestampNanos,
        UUID targetId,
        int targetEntityId,
        String itemType,
        double distanceToTarget,
        boolean projectile
) {
    public CombatAction {
        if (type == null) throw new IllegalArgumentException("type");
        itemType = itemType == null ? "UNKNOWN" : itemType;
        if (!Double.isFinite(distanceToTarget) || distanceToTarget < 0.0) distanceToTarget = -1.0;
    }
}
