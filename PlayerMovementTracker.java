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
 * Very conservative corroborative signal for multiple distinct accepted PvP targets in
 * a two-tick burst. Sword and spear attacks are excluded to avoid known area-hit mechanics.
 */
public final class MultiAuraCheck extends AbstractDetectionCheck {
    private static final int TARGET_THRESHOLD = 3;
    private static final long ALERT_COOLDOWN_MILLIS = 5_000L;
    private final Map<UUID, PlayerWindow> windows = new HashMap<>();

    public MultiAuraCheck(Consumer<CheckSignal> sink) {
        super("multiaura", "MultiAura Target Burst", CheckCategory.COMBAT, sink);
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || !(target instanceof Player victim) || action == null || action.projectile()) return;
        String item = action.itemType().toUpperCase(java.util.Locale.ROOT);
        if (item.contains("SWORD") || item.contains("SPEAR") || item.contains("MACE")) return;
        PlayerWindow state = windows.computeIfAbsent(attacker.getUniqueId(), ignored -> new PlayerWindow());
        int distinct = state.burst.record(action.serverTick(), victim.getUniqueId());
        long now = System.currentTimeMillis();
        if (distinct >= TARGET_THRESHOLD && now - state.lastAlertMillis >= ALERT_COOLDOWN_MILLIS) {
            signal(attacker.getUniqueId(), 0.62, 0.4,
                    "Three or more distinct player targets received accepted direct hits within a two-tick window using a non-sword/non-spear/non-mace item. This is corroborative evidence, not proof.");
            state.lastAlertMillis = now;
            state.burst.clear();
        }
    }

    @Override
    public void onQuit(UUID playerId) { windows.remove(playerId); }

    @Override
    public void clear() { windows.clear(); }

    private static final class PlayerWindow {
        private final MultiTargetBurstWindow burst = new MultiTargetBurstWindow();
        private long lastAlertMillis;
    }
}
