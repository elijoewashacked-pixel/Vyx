package com.apexac.listener;

import com.apexac.alert.AlertService;
import com.apexac.punishment.PunishmentManager;
import com.apexac.violation.ViolationEngine;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class RuntimeCleanupListener implements Listener {
    private final ViolationEngine violations;
    private final AlertService alerts;
    private final PunishmentManager punishments;

    public RuntimeCleanupListener(ViolationEngine violations, AlertService alerts, PunishmentManager punishments) {
        this.violations = violations;
        this.alerts = alerts;
        this.punishments = punishments;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        var id = event.getPlayer().getUniqueId();
        violations.clearPlayer(id);
        if (alerts != null) alerts.remove(id);
        if (punishments != null) punishments.remove(id);
    }
}
