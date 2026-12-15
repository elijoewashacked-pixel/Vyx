package com.apexac.mitigation;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Policy-only decision helper. Phase 1 does not apply setbacks, cancel actions, or punish players. */
public final class MitigationPolicy {
    private volatile boolean mitigationActive;
    private volatile double activationThreshold = 10.0;
    private final Set<UUID> exemptions = ConcurrentHashMap.newKeySet();

    public boolean isMitigationActive() { return mitigationActive; }
    public void setMitigationActive(boolean active) { mitigationActive = active; }
    public double getActivationThreshold() { return activationThreshold; }

    public void setActivationThreshold(double threshold) {
        if (Double.isFinite(threshold) && threshold >= 0.0) activationThreshold = threshold;
    }

    public void addExemption(UUID playerId) { if (playerId != null) exemptions.add(playerId); }
    public void removeExemption(UUID playerId) { if (playerId != null) exemptions.remove(playerId); }
    public boolean isExempt(UUID playerId) { return playerId != null && exemptions.contains(playerId); }

    public boolean shouldMitigate(UUID playerId, double violationLevel) {
        return playerId != null && !isExempt(playerId) && mitigationActive
                && Double.isFinite(violationLevel) && violationLevel >= activationThreshold;
    }
}
