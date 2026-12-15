package com.apexac.combat;

import java.util.Arrays;

/** Fixed-capacity chronological combat event buffer for one online player. */
public final class PlayerCombatTracker {
    private static final int MAX_CAPACITY = 512;
    private final CombatAction[] actions;
    private int writeIndex;
    private int size;

    public PlayerCombatTracker(int capacity) {
        actions = new CombatAction[Math.max(16, Math.min(MAX_CAPACITY, capacity))];
    }

    public synchronized void record(CombatAction action) {
        actions[writeIndex] = action;
        writeIndex = (writeIndex + 1) % actions.length;
        if (size < actions.length) size++;
    }

    public synchronized CombatAction[] snapshot() {
        CombatAction[] copy = new CombatAction[size];
        int start = size == actions.length ? writeIndex : 0;
        for (int i = 0; i < size; i++) copy[i] = actions[(start + i) % actions.length];
        return copy;
    }

    public synchronized int countSince(CombatActionType type, long nowNanos, long windowNanos) {
        long cutoff = nowNanos - Math.max(0L, windowNanos);
        int count = 0;
        for (int i = 0; i < size; i++) {
            CombatAction action = actions[(writeIndex - 1 - i + actions.length * 2) % actions.length];
            if (action.timestampNanos() >= cutoff && action.type() == type) count++;
        }
        return count;
    }

    public synchronized int getSize() { return size; }

    public synchronized void clear() {
        Arrays.fill(actions, null);
        writeIndex = 0;
        size = 0;
    }
}
