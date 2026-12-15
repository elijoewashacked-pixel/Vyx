package com.apexac.check.impl;

/** Fixed-capacity correlation window for server-observed arm swings and accepted melee hits. */
final class SwingCorrelationWindow {
    private static final int CAPACITY = 16;
    private static final long MATCH_TICKS = 2L;
    private final long[] pendingHitTicks = new long[CAPACITY];
    private int size;
    private int consecutiveUnswungHits;
    private long lastSwingTick = Long.MIN_VALUE;

    void recordSwing(long tick) {
        lastSwingTick = tick;
        boolean matched = false;
        for (int i = 0; i < size; i++) {
            if (distance(pendingHitTicks[i], tick) <= MATCH_TICKS) {
                removeAt(i--);
                matched = true;
            }
        }
        if (matched) consecutiveUnswungHits = 0;
    }

    int recordHit(long tick) {
        expire(tick);
        if (lastSwingTick != Long.MIN_VALUE && distance(lastSwingTick, tick) <= MATCH_TICKS) {
            consecutiveUnswungHits = 0;
            return consecutiveUnswungHits;
        }
        if (size == CAPACITY) {
            // If the ring is saturated, count the oldest pending hit as unmatched before reuse.
            consecutiveUnswungHits++;
            removeAt(0);
        }
        pendingHitTicks[size++] = tick;
        return consecutiveUnswungHits;
    }

    private void expire(long currentTick) {
        for (int i = 0; i < size; i++) {
            if (currentTick - pendingHitTicks[i] > MATCH_TICKS) {
                consecutiveUnswungHits++;
                removeAt(i--);
            }
        }
    }

    private void removeAt(int index) {
        int remaining = size - index - 1;
        if (remaining > 0) System.arraycopy(pendingHitTicks, index + 1, pendingHitTicks, index, remaining);
        size--;
        pendingHitTicks[size] = 0L;
    }

    int consecutiveUnswungHits() { return consecutiveUnswungHits; }
    void resetMisses() { consecutiveUnswungHits = 0; }
    int pendingHits() { return size; }

    private static long distance(long a, long b) {
        if (a >= b) return a - b;
        return b - a;
    }
}
