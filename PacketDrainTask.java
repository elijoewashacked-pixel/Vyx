package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Correlates accepted direct PvP hits with server-observed arm animation events.
 * Uses a two-tick ordering tolerance because attack and animation packets can be handled
 * in adjacent event callbacks. Review evidence only; never cancels hits.
 */
public final class NoSwingCheck extends AbstractDetectionCheck {
    private static final int REQUIRED_CONSECUTIVE_MISSES = 5;
    private final Map<UUID, SwingCorrelationWindow> windows = new HashMap<>();

    public NoSwingCheck(Consumer<CheckSignal> sink) {
        super("noswing", "NoSwing", CheckCategory.COMBAT, sink);
    }

    @Override
    public void onSwing(Player player, CombatAction action) {
        if (player == null || action == null) return;
        windows.computeIfAbsent(player.getUniqueId(), ignored -> new SwingCorrelationWindow())
                .recordSwing(action.serverTick());
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || !(target instanceof Player) || action == null || action.projectile()) return;
        if (action.itemType().toUpperCase(java.util.Locale.ROOT).contains("SPEAR")) return;
        SwingCorrelationWindow window = windows.computeIfAbsent(attacker.getUniqueId(), ignored -> new SwingCorrelationWindow());
        int misses = window.recordHit(action.serverTick());
        if (misses >= REQUIRED_CONSECUTIVE_MISSES) {
            signal(attacker.getUniqueId(), 0.58, 0.35,
                    "Repeated accepted direct PvP hits lacked a nearby server-observed arm swing; misses=" + misses
                            + ". Review only; event ordering, custom clients and protocol translation can affect this signal.");
            window.resetMisses();
        }
    }

    @Override
    public void onQuit(UUID playerId) { windows.remove(playerId); }

    @Override
    public void clear() { windows.clear(); }
}
