package com.apexac.listener;

import com.apexac.check.CheckRegistry;
import com.apexac.mitigation.MitigationPolicy;
import com.apexac.player.PlayerSession;
import com.apexac.player.PlayerTracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Objects;

/** Records only server-observed location samples and cleans transient per-player state. */
public final class PlayerLifecycleListener implements Listener {
    private final PlayerTracker playerTracker;
    private final CheckRegistry checkRegistry;
    private final MitigationPolicy mitigationPolicy;

    public PlayerLifecycleListener(PlayerTracker playerTracker, CheckRegistry checkRegistry, MitigationPolicy mitigationPolicy) {
        this.playerTracker = Objects.requireNonNull(playerTracker, "playerTracker");
        this.checkRegistry = Objects.requireNonNull(checkRegistry, "checkRegistry");
        this.mitigationPolicy = Objects.requireNonNull(mitigationPolicy, "mitigationPolicy");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) { recordCurrent(event.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || !hasChanged(from, to)) return;
        Player player = event.getPlayer();
        PlayerSession session = playerTracker.getOrCreate(player);
        long worldTick = to.getWorld() == null ? System.nanoTime() : to.getWorld().getGameTime();
        session.recordSample(PlayerSession.PositionSample.fromLocation(worldTick, to));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        var id = event.getPlayer().getUniqueId();
        playerTracker.remove(id);
        checkRegistry.clearPlayer(id);
        mitigationPolicy.removeExemption(id);
    }

    private void recordCurrent(Player player) {
        Location location = player.getLocation();
        long worldTick = location.getWorld() == null ? System.nanoTime() : location.getWorld().getGameTime();
        playerTracker.getOrCreate(player).recordSample(PlayerSession.PositionSample.fromLocation(worldTick, location));
    }

    private static boolean hasChanged(Location from, Location to) {
        return from.getWorld() != to.getWorld()
                || Double.compare(from.getX(), to.getX()) != 0
                || Double.compare(from.getY(), to.getY()) != 0
                || Double.compare(from.getZ(), to.getZ()) != 0
                || Float.compare(from.getYaw(), to.getYaw()) != 0
                || Float.compare(from.getPitch(), to.getPitch()) != 0;
    }
}
