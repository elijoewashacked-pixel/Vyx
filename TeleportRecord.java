package com.apexac.check.impl;

import java.util.UUID;

/** Tracks distinct target IDs in a two-server-tick window using a fixed array. */
final class MultiTargetBurstWindow {
    private static final int CAPACITY = 8;
    private final UUID[] targets = new UUID[CAPACITY];
    private long startTick = Long.MIN_VALUE;
    private int size;

    int record(long tick, UUID targetId) {
        if (targetId == null) return size;
        if (startTick == Long.MIN_VALUE || tick < startTick || tick - startTick > 1L) {
            clearTargets();
            startTick = tick;
        }
        for (int i = 0; i < size; i++) if (targetId.equals(targets[i])) return size;
        if (size < CAPACITY) targets[size++] = targetId;
        return size;
    }

    void clear() { clearTargets(); startTick = Long.MIN_VALUE; }
    private void clearTargets() {
        java.util.Arrays.fill(targets, null);
        size = 0;
    }
}
