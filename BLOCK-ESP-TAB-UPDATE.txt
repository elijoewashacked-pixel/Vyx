package com.apexac.packet;

import java.util.Arrays;
import java.util.function.Consumer;

/** Fixed ring of packet telemetry. Packet callbacks never call Bukkit or block on disk/network I/O. */
public final class PlayerPacketTracker {
    private static final int MAX_CAPACITY = 1024;
    private final PacketSample[] samples;
    private int writeIndex;
    private int size;
    private long nextSequence;
    private long processedSequence;

    public PlayerPacketTracker(int capacity) {
        samples = new PacketSample[Math.max(32, Math.min(MAX_CAPACITY, capacity))];
    }

    public synchronized void record(PacketSample sample) {
        PacketSample sequenced = sample.withSequence(++nextSequence);
        samples[writeIndex] = sequenced;
        writeIndex = (writeIndex + 1) % samples.length;
        if (size < samples.length) size++;
    }

    /** Copies pending samples into a caller-owned reusable buffer without allocating. */
    public synchronized int drainNewInto(PacketSample[] destination) {
        if (destination == null || destination.length == 0 || nextSequence == processedSequence) return 0;
        long oldest = Math.max(1L, nextSequence - size + 1L);
        if (processedSequence + 1L < oldest) processedSequence = oldest - 1L;
        long available = nextSequence - processedSequence;
        int count = (int) Math.min((long) destination.length, available);
        int copied = 0;
        for (long seq = processedSequence + 1L; seq <= processedSequence + count; seq++) {
            PacketSample sample = samples[(int) ((seq - 1L) % samples.length)];
            if (sample != null && sample.sequence() == seq) destination[copied++] = sample;
        }
        processedSequence += count;
        return copied;
    }

    /** Convenience API for callers that do not provide a reusable buffer. */
    public int processNew(Consumer<PacketSample> consumer) {
        if (consumer == null) return 0;
        PacketSample[] pending = new PacketSample[samples.length];
        int count = drainNewInto(pending);
        int processed = 0;
        for (int i = 0; i < count; i++) {
            try {
                consumer.accept(pending[i]);
                processed++;
            } catch (RuntimeException ignored) {
                // One faulty observer must not stop the rest of this bounded packet batch.
            }
        }
        return processed;
    }

    public synchronized int countAttacksSince(long nowNanos, long windowNanos) {
        long cutoff = nowNanos - Math.max(0L, windowNanos);
        int count = 0;
        for (int i = 0; i < size; i++) {
            PacketSample sample = samples[(writeIndex - 1 - i + samples.length * 2) % samples.length];
            if (sample.timestampNanos() >= cutoff && sample.attack()) count++;
        }
        return count;
    }

    public synchronized long getLatestSequence() { return nextSequence; }
    public synchronized int getSize() { return size; }

    public synchronized void clear() {
        Arrays.fill(samples, null);
        writeIndex = size = 0;
        nextSequence = processedSequence = 0L;
    }
}
