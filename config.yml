package com.apexac.evidence;

import com.apexac.storage.DatabaseManager;
import com.apexac.violation.CheckSignal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Bounded in-memory evidence plus optional asynchronous SQLite persistence. */
public final class EvidenceService {
    private static final int MAX_MEMORY_RECORDS = 5000;
    private final ArrayDeque<CheckSignal> memory = new ArrayDeque<>();
    private final DatabaseManager database;

    public EvidenceService(DatabaseManager database) { this.database = database; }

    public void record(CheckSignal signal, double violationLevel) {
        if (signal == null) return;
        synchronized (memory) {
            memory.addLast(signal);
            while (memory.size() > MAX_MEMORY_RECORDS) memory.removeFirst();
        }
        if (database != null) database.save(signal, violationLevel);
    }

    public List<CheckSignal> getRecent(UUID playerId, int limit) {
        if (playerId == null) return List.of();
        int safeLimit = Math.max(0, Math.min(MAX_MEMORY_RECORDS, limit));
        synchronized (memory) {
            ArrayList<CheckSignal> result = new ArrayList<>(Math.min(safeLimit, memory.size()));
            var iterator = memory.descendingIterator();
            while (iterator.hasNext() && result.size() < safeLimit) {
                CheckSignal signal = iterator.next();
                if (playerId.equals(signal.playerId())) result.add(signal);
            }
            return List.copyOf(result);
        }
    }

    public int memoryRecordCount() { synchronized (memory) { return memory.size(); } }
    public void clearMemory() { synchronized (memory) { memory.clear(); } }
}
