package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.violation.CheckSignal;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.function.Consumer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Conservative reach evidence based on actual server-confirmed melee damage and the target AABB.
 * Spear attacks, projectile damage, vehicles, and non-survival/adventure game modes are excluded.
 * The check is disabled by default and only emits review evidence; it never cancels damage.
 */
public final class ReachCheck extends AbstractDetectionCheck {
    private static final double DEFAULT_TOLERANCE = 0.60;
    private static final long EVIDENCE_WINDOW_MILLIS = 12_000L;
    private static final long ALERT_COOLDOWN_MILLIS = 10_000L;
    private final Map<UUID, OutlierState> outliers = new HashMap<>();

    public ReachCheck(Consumer<CheckSignal> sink) {
        super("reach", "Reach", CheckCategory.COMBAT, sink);
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || target == null || action == null || action.projectile()) return;
        if (attacker.getGameMode() != GameMode.SURVIVAL && attacker.getGameMode() != GameMode.ADVENTURE) return;
        if (attacker.isInsideVehicle() || target.isInsideVehicle()) return;
        if (target.getWorld() != attacker.getWorld()) return;
        if (isSpear(attacker.getInventory().getItemInMainHand().getType().name())
                || isSpear(attacker.getInventory().getItemInOffHand().getType().name())) return;

        AttributeInstance rangeAttribute = attacker.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double baseRange = rangeAttribute == null ? 3.0 : rangeAttribute.getValue();
        // Paper explicitly warns that Player#getPing is not round-trip time and must not
        // be used for anti-cheat decisions. Use a fixed conservative tolerance instead.
        double allowed = baseRange + DEFAULT_TOLERANCE;
        double actual = distanceToBox(attacker.getEyeLocation().toVector(), target.getBoundingBox());
        if (!Double.isFinite(actual) || actual <= allowed) return;

        double excess = actual - allowed;
        long now = System.currentTimeMillis();
        OutlierState state = outliers.computeIfAbsent(attacker.getUniqueId(), ignored -> new OutlierState());
        if (now - state.firstMillis > EVIDENCE_WINDOW_MILLIS || now < state.firstMillis) {
            state.firstMillis = now;
            state.count = 0;
            state.totalExcess = 0.0;
        }
        state.count++;
        state.totalExcess += excess;
        if (state.count < 2 || now - state.lastSignalMillis < ALERT_COOLDOWN_MILLIS) return;
        double averageExcess = state.totalExcess / state.count;
        double confidence = Math.min(0.82, 0.58 + Math.min(0.20, averageExcess * 0.10));
        signal(attacker.getUniqueId(), confidence, 0.5,
                String.format(java.util.Locale.ROOT,
                        "Repeated server-confirmed direct hits exceeded conservative entity range: samples=%d distance=%.3f allowed=%.3f avgExcess=%.3f; no ping-based allowance is used.",
                        state.count, actual, allowed, averageExcess));
        state.lastSignalMillis = now;
        state.firstMillis = now;
        state.count = 0;
        state.totalExcess = 0.0;
    }

    @Override
    public void onQuit(java.util.UUID playerId) {
        outliers.remove(playerId);
    }

    @Override
    public void clear() {
        outliers.clear();
    }

    private static final class OutlierState {
        private long firstMillis;
        private long lastSignalMillis;
        private int count;
        private double totalExcess;
    }

    private static boolean isSpear(String materialName) {
        return materialName != null && materialName.toUpperCase(java.util.Locale.ROOT).contains("SPEAR");
    }

    private static double distanceToBox(Vector point, BoundingBox box) {
        double x = clamp(point.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(point.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(point.getZ(), box.getMinZ(), box.getMaxZ());
        return point.distance(new Vector(x, y, z));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
