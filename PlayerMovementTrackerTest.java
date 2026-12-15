package com.apexac.packet;

import com.apexac.check.CheckManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;
import java.util.logging.Level;

/** Moves packet observations from network callback context onto the Bukkit primary thread. */
public final class PacketDrainTask {
    private final Plugin plugin;
    private final PacketObservationService observations;
    private final CheckManager checks;
    private final PacketSample[] drainBuffer = new PacketSample[1024];
    private BukkitTask task;

    public PacketDrainTask(Plugin plugin, PacketObservationService observations, CheckManager checks) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.observations = Objects.requireNonNull(observations, "observations");
        this.checks = Objects.requireNonNull(checks, "checks");
    }

    public void start() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                int count = observations.drainNewInto(player.getUniqueId(), drainBuffer);
                for (int i = 0; i < count; i++) {
                    PacketSample sample = drainBuffer[i];
                    drainBuffer[i] = null;
                    if (sample != null) {
                        try {
                            checks.onPacket(player, sample);
                        } catch (RuntimeException ex) {
                            plugin.getLogger().log(Level.WARNING, "A packet observation check failed for " + player.getUniqueId(), ex);
                        }
                    }
                }
            }
        }, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
