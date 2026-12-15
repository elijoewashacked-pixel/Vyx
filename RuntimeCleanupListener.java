package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Small dispatch layer for implemented checks. No per-tick full scans of disabled checks. */
public final class CheckManager {
    private final CheckRegistry registry;
    private final List<DetectionCheck> checks = new CopyOnWriteArrayList<>();

    public CheckManager(CheckRegistry registry) { this.registry = registry; }

    public void register(DetectionCheck check, boolean enabled) {
        check.setEnabled(enabled);
        registry.register(check);
        checks.add(check);
    }

    public void onSwing(Player player, CombatAction action) {
        for (DetectionCheck check : checks) {
            if (check.isEnabled()) check.onSwing(player, action);
        }
    }

    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        for (DetectionCheck check : checks) {
            if (check.isEnabled()) check.onConfirmedHit(attacker, target, action);
        }
    }

    public void onPacket(Player player, PacketSample sample) {
        for (DetectionCheck check : checks) {
            if (check.isEnabled()) check.onPacket(player, sample);
        }
    }

    public void onQuit(UUID playerId) {
        for (DetectionCheck check : checks) check.onQuit(playerId);
    }

    public List<DetectionCheck> all() { return List.copyOf(checks); }

    public boolean setEnabled(String id, boolean enabled) {
        for (DetectionCheck check : checks) {
            if (check.id().equalsIgnoreCase(id)) {
                check.setEnabled(enabled);
                return true;
            }
        }
        return false;
    }

    public void clear() {
        for (DetectionCheck check : checks) check.clear();
        checks.clear();
    }
}
