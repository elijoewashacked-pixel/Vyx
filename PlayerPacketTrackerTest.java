package com.apexac.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

/** Optional PacketEvents adapter. It records raw observations only and never cancels packets. */
public final class PacketEventsBridge {
    private final Plugin plugin;
    private final PacketObservationService observations;
    private PacketListenerAbstract listener;
    private boolean started;

    public PacketEventsBridge(Plugin plugin, PacketObservationService observations) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.observations = Objects.requireNonNull(observations, "observations");
    }

    public boolean start() {
        if (started) return true;
        try {
            if (PacketEvents.getAPI() == null || !PacketEvents.getAPI().isInitialized()) {
                plugin.getLogger().warning("PacketEvents is present but not initialized; packet-based features remain unavailable.");
                return false;
            }
            listener = new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
                @Override
                public void onPacketReceive(PacketReceiveEvent event) {
                    try {
                        UUID playerId = event.getUser().getUUID();
                        if (playerId == null) return;
                        String packetName = event.getPacketName();
                        long now = System.nanoTime();
                        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
                            WrapperPlayClientPlayerFlying movement = new WrapperPlayClientPlayerFlying(event);
                            var location = movement.getLocation();
                            observations.record(playerId, new PacketSample(0L, now, packetName,
                                    false, -1, true, movement.hasPositionChanged(), movement.hasRotationChanged(),
                                    location.getX(), location.getY(), location.getZ(),
                                    location.getYaw(), location.getPitch(), movement.isOnGround()));
                            return;
                        }
                        if (packetName != null && packetName.toUpperCase(java.util.Locale.ROOT).contains("INTERACT_ENTITY")) {
                            WrapperPlayClientInteractEntity interaction = new WrapperPlayClientInteractEntity(event);
                            boolean attack = "ATTACK".equals(interaction.getAction().name());
                            observations.record(playerId, new PacketSample(0L, now, packetName,
                                    attack, interaction.getEntityId(), false, false, false,
                                    0.0, 0.0, 0.0, 0.0f, 0.0f, false));
                            return;
                        }
                        // Ignore unrelated packet types; retaining them adds memory and CPU cost
                        // without contributing to the current detection set.
                    } catch (LinkageError | RuntimeException ex) {
                        // Malformed/unsupported packet observations must never disrupt packet processing.
                        plugin.getLogger().log(Level.FINE, "Unable to record a PacketEvents observation.", ex);
                    }
                }
            };
            PacketEvents.getAPI().getEventManager().registerListener(listener);
            started = true;
            plugin.getLogger().info("PacketEvents adapter registered; packet observations are enabled.");
            return true;
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "PacketEvents integration could not start; continuing without packet features.", ex);
            listener = null;
            started = false;
            return false;
        }
    }

    public void stop() {
        if (!started || listener == null) return;
        try {
            PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not unregister PacketEvents listener cleanly.", ex);
        } finally {
            listener = null;
            started = false;
        }
    }

    public boolean isStarted() { return started; }
}
