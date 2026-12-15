package com.apexac.alert;

import com.apexac.config.ConfigManager;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.violation.CheckSignal;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Staff alert delivery with a per-player cooldown; reads in-memory configuration only. */
public final class AlertService {
    private final Plugin plugin;
    private final ConfigManager configs;
    private final DiscordWebhookService discord;
    private final Map<UUID, AlertWindow> alertWindows = new ConcurrentHashMap<>();

    public AlertService(Plugin plugin, ConfigManager configs, DiscordWebhookService discord) {
        this.plugin = plugin;
        this.configs = configs;
        this.discord = discord;
    }

    public void publish(CheckSignal signal, double violationTotal, int ping, double tps) {
        if (signal == null) return;
        var alerts = configs.get("alerts.yml");
        if (alerts == null || !alerts.getBoolean("enabled", false)) return;
        String permission = alerts.getString("staff-permission", "apexac.alerts");
        long now = System.nanoTime();
        boolean rateLimitEnabled = alerts.getBoolean("rate-limit.enabled", true);
        long cooldown = Math.max(0L, alerts.getLong("rate-limit.cooldown-ms", 750L)) * 1_000_000L;
        int maxPerMinute = Math.max(1, Math.min(60, alerts.getInt("rate-limit.max-per-player-per-minute", 6)));
        if (rateLimitEnabled && !alertWindows.computeIfAbsent(signal.playerId(), ignored -> new AlertWindow())
                .allow(now, cooldown, maxPerMinute)) return;

        Player target = Bukkit.getPlayer(signal.playerId());
        String playerName = target == null ? signal.playerId().toString() : target.getName();
        String message = ChatColor.DARK_PURPLE + "[APEX] " + ChatColor.GRAY + playerName
                + ChatColor.WHITE + " flagged " + ChatColor.YELLOW + signal.checkName()
                + ChatColor.GRAY + " (confidence " + String.format(java.util.Locale.ROOT, "%.2f", signal.confidence())
                + ", VL " + String.format(java.util.Locale.ROOT, "%.2f", violationTotal) + ")";
        if (alerts.getBoolean("include.ping", true)) message += ChatColor.DARK_GRAY + " ping=" + ping;
        if (alerts.getBoolean("include.tps", true)) message += ChatColor.DARK_GRAY + " tps=" + String.format(java.util.Locale.ROOT, "%.1f", tps);
        message += ChatColor.GRAY + " — " + ChatColor.WHITE + signal.detail();
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission(permission)) staff.sendMessage(message);
        }

        var integrations = configs.get("integrations.yml");
        if (discord != null && integrations != null && integrations.getBoolean("discord.enabled", false)
                && integrations.getBoolean("discord.send-alerts", false)) {
            String webhook = integrations.getString("discord.webhook-url", "");
            String username = integrations.getString("discord.username", "APEX AC");
            discord.send(webhook, username, "[APEX AC] " + playerName + " flagged " + signal.checkName()
                    + " (confidence " + String.format(java.util.Locale.ROOT, "%.2f", signal.confidence())
                    + ", VL " + String.format(java.util.Locale.ROOT, "%.2f", violationTotal) + ") — " + signal.detail());
        }
    }

    public void remove(UUID playerId) { if (playerId != null) alertWindows.remove(playerId); }
    public void clear() { alertWindows.clear(); }

    private static final class AlertWindow {
        private static final long MINUTE_NANOS = 60_000_000_000L;
        private final long[] recent = new long[60];
        private int index;
        private int size;
        private long lastAlert;

        synchronized boolean allow(long now, long cooldown, int maximum) {
            if (lastAlert > 0L && now - lastAlert >= 0L && now - lastAlert < cooldown) return false;
            int active = 0;
            for (int i = 0; i < size; i++) {
                long value = recent[(index - 1 - i + recent.length) % recent.length];
                if (now - value >= 0L && now - value < MINUTE_NANOS) active++;
            }
            if (active >= maximum) return false;
            recent[index] = now;
            index = (index + 1) % recent.length;
            if (size < recent.length) size++;
            lastAlert = now;
            return true;
        }
    }
}
