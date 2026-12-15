package com.apexac.movement;

import java.util.Objects;
import java.util.UUID;

/** A player world/location transition; setback is explicit, never inferred from cause. */
public record TeleportRecord(
        long tick,
        long timestampMillis,
        UUID fromWorldId,
        UUID toWorldId,
        double fromX,
        double fromY,
        double fromZ,
        double toX,
        double toY,
        double toZ,
        String causeName,
        boolean setback
) {
    public TeleportRecord {
        Objects.requireNonNull(fromWorldId, "fromWorldId");
        Objects.requireNonNull(toWorldId, "toWorldId");
        Objects.requireNonNull(causeName, "causeName");
    }
}
