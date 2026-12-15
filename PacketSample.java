package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.packet.PacketSample;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Experimental sustained movement-update rate check. Uses packet-arrival timestamps over a
 * long window to reduce burst/jitter effects. Emits review evidence only; never rate-limits.
 */
public final class TimerCheck extends AbstractDetectionCheck {
    private static final long WINDOW_NANOS = 5_000_000_000L;
    private static final long MIN_SPAN_NANOS = 4_500_000_000L;
    private static final int MIN_SAMPLES = 122;
    private static final double RATE_THRESHOLD = 26.0;
    private static final long ALERT_COOLDOWN_NANOS = 10_000_000_000L;
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public TimerCheck(Consumer<CheckSignal> sink) {
        super("timer", "Sustained Movement Packet Rate", CheckCategory.MOVEMENT, sink);
    }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.movementPacket()) return;
        if (!sample.positionChanged() && !sample.rotationChanged()) return;
        PlayerWindow state = windows.computeIfAbsent(player.getUniqueId(), ignored -> new PlayerWindow());
        if (!state.window.record(sample.timestampNanos())) return;
        double rate = state.window.ratePerSecond(sample.timestampNanos(), WINDOW_NANOS,
                MIN_SAMPLES, MIN_SPAN_NANOS);
        if (rate < RATE_THRESHOLD) return;
        if (state.lastAlertNanos > 0L && sample.timestampNanos() - state.lastAlertNanos >= 0L
                && sample.timestampNanos() - state.lastAlertNanos < ALERT_COOLDOWN_NANOS) return;
        signal(player.getUniqueId(), 0.55, 0.30,
                String.format(java.util.Locale.ROOT,
                        "Sustained active movement packet rate %.1f/s over a five-second window. Packet arrival can be affected by transport and server scheduling; review only.", rate));
        state.lastAlertNanos = sample.timestampNanos();
    }

    @Override
    public void onQuit(UUID playerId) { windows.remove(playerId); }

    @Override
    public void clear() { windows.clear(); }

    private static final class PlayerWindow {
        private final MovementPacketRateWindow window = new MovementPacketRateWindow(192);
        private long lastAlertNanos;
    }
}
