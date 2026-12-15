package com.apexac.movement;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.util.Vector;
import org.bukkit.plugin.Plugin;

import java.util.Objects;

/** Feeds movement snapshots and external-motion markers; it never cancels or modifies events. */
public final class MovementTrackerListener implements Listener {
    private final Plugin plugin;
    private final MovementTrackingService trackingService;

    public MovementTrackerListener(Plugin plugin, MovementTrackingService trackingService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.trackingService = Objects.requireNonNull(trackingService, "trackingService");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        trackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        // PlayerTeleportEvent subclasses PlayerMoveEvent; the teleport handler records the transition.
        if (event instanceof PlayerTeleportEvent) return;
        Location to = event.getTo();
        if (to == null) return;
        trackingService.captureFromPlayer(event.getPlayer(), Bukkit.getCurrentTick(), to);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || from.getWorld() == null || to.getWorld() == null) return;

        // A PLUGIN/UNKNOWN teleport is not automatically an anti-cheat setback.
        // APEX AC must explicitly mark its own setbacks when it later performs one.
        TeleportRecord record = new TeleportRecord(
                Bukkit.getCurrentTick(),
                System.currentTimeMillis(),
                from.getWorld().getUID(),
                to.getWorld().getUID(),
                from.getX(), from.getY(), from.getZ(),
                to.getX(), to.getY(), to.getZ(),
                event.getCause().name(),
                false
        );
        Player player = event.getPlayer();
        trackingService.recordTeleport(player.getUniqueId(), record);
        // Teleport callbacks occur before the destination state is fully synchronized.
        // Capture a fresh state on the next server task rather than mixing old-world flags
        // with the destination coordinates from the event.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                trackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerVelocity(PlayerVelocityEvent event) {
        Vector velocity = event.getVelocity();
        trackingService.recordImpulse(
                event.getPlayer().getUniqueId(),
                ImpulseRecord.ImpulseSource.VELOCITY_EVENT,
                Bukkit.getCurrentTick(),
                velocity.getX(), velocity.getY(), velocity.getZ()
        );
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityKnockback(EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Vector knockback = event.getKnockback();
        ImpulseRecord.ImpulseSource source = switch (event.getCause()) {
            case EXPLOSION -> ImpulseRecord.ImpulseSource.EXPLOSION;
            case UNKNOWN -> ImpulseRecord.ImpulseSource.UNKNOWN;
            default -> ImpulseRecord.ImpulseSource.KNOCKBACK;
        };
        trackingService.recordImpulse(
                player.getUniqueId(), source, Bukkit.getCurrentTick(),
                knockback.getX(), knockback.getY(), knockback.getZ()
        );
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        trackingService.remove(event.getPlayer().getUniqueId());
    }
}
