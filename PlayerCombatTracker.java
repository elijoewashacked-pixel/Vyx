package com.apexac.api;

import com.apexac.check.CheckManager;
import com.apexac.check.DetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.combat.CombatTrackingService;
import com.apexac.evidence.EvidenceService;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.movement.MovementTrackingService;
import com.apexac.violation.CheckSignal;
import com.apexac.violation.ViolationEngine;
import com.apexac.violation.ViolationSnapshot;
import com.apexac.violation.ViolationPipeline;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Stable read-oriented integration facade for other plugins. Custom check registration is
 * main-thread only; all returned collections are immutable snapshots.
 */
public final class ApexAcAPI {
    public record CheckInfo(String id, String name, CheckCategory category, boolean enabled) { }

    private final CheckManager checks;
    private final MovementTrackingService movement;
    private final CombatTrackingService combat;
    private final ViolationEngine violations;
    private final EvidenceService evidence;
    private final ViolationPipeline pipeline;

    public ApexAcAPI(CheckManager checks, MovementTrackingService movement,
                     CombatTrackingService combat, ViolationEngine violations,
                     EvidenceService evidence, ViolationPipeline pipeline) {
        this.checks = Objects.requireNonNull(checks, "checks");
        this.movement = Objects.requireNonNull(movement, "movement");
        this.combat = Objects.requireNonNull(combat, "combat");
        this.violations = Objects.requireNonNull(violations, "violations");
        this.evidence = Objects.requireNonNull(evidence, "evidence");
        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
    }

    public List<CheckInfo> getChecks() {
        return checks.all().stream()
                .map(check -> new CheckInfo(check.id(), check.name(), check.category(), check.isEnabled()))
                .toList();
    }

    public void registerCheck(DetectionCheck check, boolean enabled) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("APEX AC check registration must run on the primary server thread.");
        }
        checks.register(Objects.requireNonNull(check, "check"), enabled);
    }

    /** Submit an external check observation; the pipeline marshals processing to the main thread. */
    public void submitSignal(CheckSignal signal) {
        pipeline.accept(Objects.requireNonNull(signal, "signal"));
    }

    public MovementStateSnapshot[] getMovementHistory(UUID playerId) {
        var tracker = movement.get(playerId);
        return tracker == null ? new MovementStateSnapshot[0] : tracker.snapshotHistory();
    }

    public CombatAction[] getCombatHistory(UUID playerId) {
        var tracker = combat.get(playerId);
        return tracker == null ? new CombatAction[0] : tracker.snapshot();
    }

    public ViolationSnapshot getViolationSnapshot(UUID playerId, long distinctWindowMillis) {
        return violations.snapshot(playerId, distinctWindowMillis);
    }

    public List<CheckSignal> getRecentEvidence(UUID playerId, int limit) {
        return evidence.getRecent(playerId, limit);
    }
}
