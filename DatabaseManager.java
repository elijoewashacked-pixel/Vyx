package com.apexac.combat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

/** Records observable combat events at MONITOR priority; never modifies gameplay. */
public final class CombatTrackerListener implements Listener {
    private final CombatTrackingService tracking;
    private final com.apexac.check.CheckManager checkManager;

    public CombatTrackerListener(CombatTrackingService tracking, com.apexac.check.CheckManager checkManager) {
        this.tracking = Objects.requireNonNull(tracking, "tracking");
        this.checkManager = Objects.requireNonNull(checkManager, "checkManager");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        CombatAction action = new CombatAction(
                CombatActionType.SWING, Bukkit.getCurrentTick(), System.nanoTime(), null, -1,
                player.getInventory().getItemInMainHand().getType().name(), -1.0, false);
        tracking.record(player.getUniqueId(), action);
        checkManager.onSwing(player, action);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Entity target = event.getRightClicked();
        tracking.record(player.getUniqueId(), new CombatAction(
                CombatActionType.ENTITY_INTERACT, Bukkit.getCurrentTick(), System.nanoTime(), target.getUniqueId(),
                target.getEntityId(), player.getInventory().getItemInMainHand().getType().name(),
                distanceToBox(player.getEyeLocation(), target), false));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConfirmedHit(EntityDamageByEntityEvent event) {
        Player attacker = resolvePlayer(event.getDamager());
        if (attacker == null) return;
        Entity target = event.getEntity();
        boolean projectile = event.getDamager() instanceof Projectile;
        CombatAction action = new CombatAction(
                CombatActionType.CONFIRMED_HIT, Bukkit.getCurrentTick(), System.nanoTime(), target.getUniqueId(),
                target.getEntityId(), attacker.getInventory().getItemInMainHand().getType().name(),
                distanceToBox(attacker.getEyeLocation(), target), projectile);
        tracking.record(attacker.getUniqueId(), action);
        checkManager.onConfirmedHit(attacker, target, action);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        tracking.record(player.getUniqueId(), new CombatAction(
                CombatActionType.PROJECTILE_LAUNCH, Bukkit.getCurrentTick(), System.nanoTime(), null, -1,
                player.getInventory().getItemInMainHand().getType().name(), -1.0, true));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        tracking.record(player.getUniqueId(), new CombatAction(
                CombatActionType.ITEM_CONSUME, Bukkit.getCurrentTick(), System.nanoTime(), null, -1,
                event.getItem().getType().name(), -1.0, false));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHotbar(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        tracking.record(player.getUniqueId(), new CombatAction(
                CombatActionType.HOTBAR_CHANGE, Bukkit.getCurrentTick(), System.nanoTime(), null, -1,
                player.getInventory().getItem(event.getNewSlot()).getType().name(), -1.0, false));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        tracking.remove(playerId);
        checkManager.onQuit(playerId);
    }

    private static Player resolvePlayer(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        return null;
    }

    private static double distanceToBox(Location eye, Entity target) {
        if (eye.getWorld() == null || target.getWorld() != eye.getWorld()) return -1.0;
        BoundingBox box = target.getBoundingBox();
        Vector p = eye.toVector();
        double x = clamp(p.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(p.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(p.getZ(), box.getMinZ(), box.getMaxZ());
        return p.distance(new Vector(x, y, z));
    }

    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
}
