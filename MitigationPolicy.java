package com.apexac.check;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAccumulator;

/** Registry and bounded-by-player/check violation totals; contains no detection or punishment logic. */
public final class CheckRegistry {
    private final Map<String, Check> checks = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, DoubleAccumulator>> violations = new ConcurrentHashMap<>();

    public void register(Check check) {
        Objects.requireNonNull(check, "check");
        Check previous = checks.putIfAbsent(normalize(check.id()), check);
        if (previous != null) throw new IllegalArgumentException("A check with id '" + check.id() + "' is already registered.");
    }

    public void unregister(String id) {
        if (id == null) return;
        String normalized = normalize(id);
        checks.remove(normalized);
        for (Map<String, DoubleAccumulator> perCheck : violations.values()) perCheck.remove(normalized);
    }
    public Check get(String id) { return id == null ? null : checks.get(normalize(id)); }
    public Collection<Check> all() { return List.copyOf(checks.values()); }

    public void recordViolation(UUID playerId, String checkId, double amount) {
        if (playerId == null || checkId == null || checkId.isBlank() || !Double.isFinite(amount) || amount <= 0.0) return;
        String normalized = normalize(checkId);
        // Only registered checks may accrue totals, keeping each player's map bounded by registry size.
        if (!checks.containsKey(normalized)) return;
        violations.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(normalized, ignored -> new DoubleAccumulator(
                        (current, added) -> Math.min(1_000_000.0, current + added), 0.0))
                .accumulate(Math.min(100.0, amount));
    }

    public double getViolationLevel(UUID playerId, String checkId) {
        if (playerId == null || checkId == null) return 0.0;
        Map<String, DoubleAccumulator> perCheck = violations.get(playerId);
        if (perCheck == null) return 0.0;
        DoubleAccumulator total = perCheck.get(normalize(checkId));
        return total == null ? 0.0 : total.get();
    }

    public void clearPlayer(UUID playerId) { if (playerId != null) violations.remove(playerId); }
    public void clearAllViolations() { violations.clear(); }
    public void clearAll() { checks.clear(); violations.clear(); }

    private static String normalize(String value) { return value.trim().toLowerCase(Locale.ROOT); }
}
