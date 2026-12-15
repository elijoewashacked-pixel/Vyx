package com.apexac.check.impl;

/** Fixed-size monotonic timestamp window; no per-packet allocation. */
final class MovementPacketRateWindow {
    private final long[] times;
    private int index;
    private int size;
    private long lastTimestamp;

    MovementPacketRateWindow(int capacity) {
        times = new long[Math.max(64, Math.min(512, capacity))];
    }

    boolean record(long timestampNanos) {
        if (timestampNanos <= 0L || (lastTimestamp > 0L && timestampNanos <= lastTimestamp)) return false;
        times[index] = timestampNanos;
        index = (index + 1) % times.length;
        if (size < times.length) size++;
        lastTimestamp = timestampNanos;
        return true;
    }

    double ratePerSecond(long nowNanos, long windowNanos, int minimumSamples, long minimumSpanNanos) {
        long cutoff = nowNanos - windowNanos;
        int count = 0;
        long oldest = Long.MAX_VALUE;
        long newest = Long.MIN_VALUE;
        for (int i = 0; i < size; i++) {
            long value = times[(index - 1 - i + times.length * 2) % times.length];
            if (value >= cutoff && value <= nowNanos) {
                count++;
                oldest = Math.min(oldest, value);
                newest = Math.max(newest, value);
            }
        }
        if (count < minimumSamples || oldest == Long.MAX_VALUE || newest - oldest < minimumSpanNanos) return 0.0;
        return (count - 1) * 1_000_000_000.0 / (newest - oldest);
    }

    void clear() {
        java.util.Arrays.fill(times, 0L);
        index = size = 0;
        lastTimestamp = 0L;
    }
}
