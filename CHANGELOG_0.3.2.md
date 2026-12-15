package com.apexac.punishment;

import com.apexac.config.ConfigManager;
import com.apexac.violation.CheckSignal;
import com.apexac.violation.ViolationEngine;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Configurable command dispatcher. Disabled by default and requires distinct checks + confidence. */
public final class PunishmentManager {
    private final Plugin plugin;
    private final ConfigManager configs;
    private final ViolationEngine violations;
    private final Map<UUID, Long> lastPunishment = new ConcurrentHashMap<>();

    public PunishmentManager(Plugin plugin, ConfigManager configs, ViolationEngine violations) {
        this.plugin = plugin;
        this.configs = configs;
        this.violations = violations;
    }

    public void evaluate(CheckSignal signal, double totalViolation) {
        if (signal == null || !Bukkit.isPrimaryThread()) return;
        var cfg = configs.get("punishments.yml");
        if (cfg == null || !cfg.getBoolean("enabled", false)
                || !"ENFORCE".equalsIgnoreCase(cfg.getString("mode", "REVIEW"))) return;
        double minConfidence = cfg.getDouble("minimum-confidence", 0.98);
        double minVl = cfg.getDouble("minimum-total-vl", 50.0);
        boolean requireMultiple = cfg.getBoolean("require-multiple-checks", true);
        int minDistinct = requireMultiple ? Math.max(2, cfg.getInt("minimum-distinct-checks", 2)) : 1;
        long window = Math.max(1000L, cfg.getLong("distinct-window-ms", 60000L));
        if (signal.confidence() < minConfidence || totalViolation < minVl
                || violations.getDistinctChecks(signal.playerId(), window) < minDistinct) return;

        Player player = Bukkit.getPlayer(signal.playerId());
        if (player == null || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR
                || player.hasPermission("apexac.exempt")) return;
        var commands = cfg.getStringList("commands");
        if (commands == null || commands.stream().noneMatch(value -> value != null && !value.isBlank())) return;
        long now = System.currentTimeMillis();
        long cooldown = Math.max(10000L, cfg.getLong("player-cooldown-ms", 120000L));
        Long last = lastPunishment.get(signal.playerId());
        if (last != null && now - last < cooldown) return;
        lastPunishment.put(signal.playerId(), now);

        for (String template : commands) {
            if (template == null || template.isBlank()) continue;
            String command = template.replace("{player}", player.getName())
                    .replace("{uuid}", player.getUniqueId().toString())
                    .replace("{check}", signal.checkId())
                    .replace("{vl}", String.format(java.util.Locale.ROOT, "%.2f", totalViolation));
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        }
    }

    public void remove(UUID playerId) { if (playerId != null) lastPunishment.remove(playerId); }
    public void clear() { lastPunishment.clear(); }
}
