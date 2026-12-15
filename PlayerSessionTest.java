package com.apexac.packet;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Objects;

public final class PacketLifecycleListener implements Listener {
    private final PacketObservationService observations;
    public PacketLifecycleListener(PacketObservationService observations) {
        this.observations = Objects.requireNonNull(observations, "observations");
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) { observations.remove(event.getPlayer().getUniqueId()); }
}
