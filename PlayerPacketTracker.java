package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.violation.CheckSignal;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Review-only obstruction correlation on accepted direct PvP hits. Requires the target to
 * intersect the attacker's current view ray, then checks whether a precise block collision
 * occurs before the entity. The check intentionally has conservative angle/range gates.
 */
public final class WallHitCheck extends AbstractDetectionCheck {
    private static final double MAX_CHECK_RANGE = 4.75;
    private static final double MIN_VIEW_DOT = 0.985; // approximately ten degrees
    private static final double ENTITY_RAY_SIZE = 0.08;
    private static final long WINDOW_MILLIS = 8_000L;
    private static final long ALERT_COOLDOWN_MILLIS = 8_000L;
    private final Map<UUID, EvidenceWindow> evidence = new HashMap<>();

    public WallHitCheck(Consumer<CheckSignal> sink) {
        super("wallhit", "WallHit Occlusion", CheckCategory.COMBAT, sink);
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || target == null || action == null || action.projectile()) return;
        if (!(target instanceof Player) || attacker.getWorld() != target.getWorld()) return;
        if (attacker.isInsideVehicle() || target.isInsideVehicle()) return;
        if (isSpear(action.itemType())) return;

        Location eye = attacker.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        Vector center = new Vector(
                (target.getBoundingBox().getMinX() + target.getBoundingBox().getMaxX()) * 0.5,
                (target.getBoundingBox().getMinY() + target.getBoundingBox().getMaxY()) * 0.5,
                (target.getBoundingBox().getMinZ() + target.getBoundingBox().getMaxZ()) * 0.5);
        Vector toCenter = center.subtract(eye.toVector());
        double centerDistance = toCenter.length();
        if (!Double.isFinite(centerDistance) || centerDistance < 0.1 || centerDistance > MAX_CHECK_RANGE) return;
        Vector targetDirection = toCenter.clone().normalize();
        if (direction.dot(targetDirection) < MIN_VIEW_DOT) return;

        double rayLength = Math.min(MAX_CHECK_RANGE, centerDistance + 0.35);
        RayTraceResult entityRay = attacker.getWorld().rayTraceEntities(
                eye, direction, rayLength, ENTITY_RAY_SIZE,
                entity -> entity.getUniqueId().equals(target.getUniqueId()));
        if (entityRay == null || entityRay.getHitEntity() == null || entityRay.getHitPosition() == null) return;

        double entityDistance = eye.toVector().distance(entityRay.getHitPosition());
        if (!Double.isFinite(entityDistance) || entityDistance <= 0.1) return;
        RayTraceResult blockRay = attacker.getWorld().rayTraceBlocks(
                eye, direction, entityDistance, FluidCollisionMode.NEVER, true);
        if (blockRay == null || blockRay.getHitBlock() == null || blockRay.getHitPosition() == null) return;
        double blockDistance = eye.toVector().distance(blockRay.getHitPosition());
        if (!Double.isFinite(blockDistance) || blockDistance + 0.15 >= entityDistance) return;

        long now = System.currentTimeMillis();
        EvidenceWindow state = evidence.computeIfAbsent(attacker.getUniqueId(), ignored -> new EvidenceWindow());
        if (now < state.firstMillis || now - state.firstMillis > WINDOW_MILLIS) {
            state.firstMillis = now;
            state.count = 0;
        }
        state.count++;
        if (state.count >= 2 && now - state.lastAlertMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(attacker.getUniqueId(), 0.60, 0.35,
                    "Repeated accepted direct PvP hits had a current view ray intersecting the target while a precise block collision lay in front of it. Partial-block and packet/state timing cases require review.");
            state.lastAlertMillis = now;
            state.firstMillis = now;
            state.count = 0;
        }
    }

    @Override
    public void onQuit(UUID playerId) { evidence.remove(playerId); }

    @Override
    public void clear() { evidence.clear(); }

    private static boolean isSpear(String itemType) {
        return itemType != null && itemType.toUpperCase(java.util.Locale.ROOT).contains("SPEAR");
    }

    private static final class EvidenceWindow {
        private long firstMillis;
        private long lastAlertMillis;
        private int count;
    }
}
