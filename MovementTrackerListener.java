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
 * Experimental high-rate attack cadence heuristic. Packet arrival timing is noisy, so this
 * emits low-impact review evidence only and is disabled by default. It is not proof of automation.
 */
public final class AutoClickerCheck extends AbstractDetectionCheck {
    private static final int CAPACITY = 64;
    private static final long WINDOW_NANOS = 2_000_000_000L;
    private final Map<UUID, ClickWindow> windows = new HashMap<>();

    public AutoClickerCheck(Consumer<CheckSignal> sink) {
        super("autoclicker", "AutoClicker Rate Pattern", CheckCategory.COMBAT, sink);
    }

    @Override
    public synchronized void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.attack()) return;
        ClickWindow window = windows.computeIfAbsent(player.getUniqueId(), ignored -> new ClickWindow());
        if (!window.add(sample.timestampNanos())) return;
        if (window.size < 40) return;
        long oldest = window.get(window.size - 1);
        long newest = window.get(0);
        long span = newest - oldest;
        if (span < 1_000_000_000L || span > WINDOW_NANOS) return;
        double cps = (window.size - 1) * 1_000_000_000.0 / span;
        if (cps < 28.0) return;
        int intervalCount = window.size - 1;
        double mean = 0.0;
        for (int i = 0; i < intervalCount; i++) mean += window.get(i) - window.get(i + 1);
        mean /= intervalCount;
        if (!Double.isFinite(mean) || mean <= 0.0) return;
        double variance = 0.0;
        for (int i = 0; i < intervalCount; i++) {
            double delta = (window.get(i) - window.get(i + 1)) - mean;
            variance += delta * delta;
        }
        double coefficientOfVariation = Math.sqrt(variance / intervalCount) / mean;
        // Very regular high-rate intervals over at least 40 attacks are unusual, but not conclusive.
        if (coefficientOfVariation <= 0.025) {
            signal(player.getUniqueId(), 0.68, 0.5,
                    String.format(java.util.Locale.ROOT,
                            "Experimental attack cadence pattern: %.1f attacks/s, interval CV=%.4f over %d packets. Review only; packet jitter and input methods can affect this heuristic.",
                            cps, coefficientOfVariation, window.size));
            window.clear(); // avoid flooding on the same sustained burst
        }
    }

    @Override
    public synchronized void onQuit(UUID playerId) { windows.remove(playerId); }

    private static final class ClickWindow {
        private final long[] times = new long[CAPACITY];
        private int index;
        private int size;
        boolean add(long timestamp) {
            if (timestamp <= 0L) return false;
            if (size > 0 && timestamp <= get(0)) return false;
            times[index] = timestamp;
            index = (index + 1) % times.length;
            if (size < times.length) size++;
            return true;
        }
        long get(int newestOffset) {
            return times[(index - 1 - newestOffset + times.length * 2) % times.length];
        }
        void clear() { index = size = 0; }
    }
}
