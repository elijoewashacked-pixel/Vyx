package com.apexac.command;

import com.apexac.ApexAcPlugin;
import com.apexac.check.DetectionCheck;
import com.apexac.diagnostics.DiagnosticsService;
import com.apexac.util.MessageFormatter;
import com.apexac.violation.CheckSignal;
import com.apexac.violation.ViolationSnapshot;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Administrative interface for diagnostics, checks and bounded recent evidence. */
public final class ApexAcCommand implements CommandExecutor, TabCompleter {
    private final ApexAcPlugin plugin;
    private final DiagnosticsService diagnostics;

    public ApexAcCommand(ApexAcPlugin plugin, DiagnosticsService diagnostics) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.diagnostics = Objects.requireNonNull(diagnostics, "diagnostics");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info", "status" -> {
                if (!sender.hasPermission("apexac.info")) yield noPermission(sender);
                sendInfo(sender);
                yield true;
            }
            case "reload" -> {
                if (!sender.hasPermission("apexac.reload")) yield noPermission(sender);
                reload(sender);
                yield true;
            }
            case "debug" -> {
                if (!sender.hasPermission("apexac.debug")) yield noPermission(sender);
                debug(sender, args);
                yield true;
            }
            case "checks" -> {
                if (!sender.hasPermission("apexac.checks")) yield noPermission(sender);
                sendChecks(sender);
                yield true;
            }
            case "evidence", "report" -> {
                String permission = args[0].equalsIgnoreCase("report") ? "apexac.report" : "apexac.evidence";
                if (!sender.hasPermission(permission)) yield noPermission(sender);
                sendEvidence(sender, args);
                yield true;
            }
            case "alerts" -> {
                if (!sender.hasPermission("apexac.alerts")) yield noPermission(sender);
                sendAlertStatus(sender);
                yield true;
            }
            default -> {
                sender.sendMessage(prefix() + ChatColor.RED + "Unknown subcommand. Use /apexac help.");
                yield true;
            }
        };
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(prefix() + ChatColor.AQUA + "APEX AC commands");
        if (sender.hasPermission("apexac.info")) sender.sendMessage(ChatColor.YELLOW + "/apexac info" + ChatColor.GRAY + " - diagnostics");
        if (sender.hasPermission("apexac.reload")) sender.sendMessage(ChatColor.YELLOW + "/apexac reload" + ChatColor.GRAY + " - reload YAML settings");
        if (sender.hasPermission("apexac.debug")) sender.sendMessage(ChatColor.YELLOW + "/apexac debug <on|off>" + ChatColor.GRAY + " - toggle debug mode");
        if (sender.hasPermission("apexac.checks")) sender.sendMessage(ChatColor.YELLOW + "/apexac checks" + ChatColor.GRAY + " - list implemented checks");
        if (sender.hasPermission("apexac.evidence")) sender.sendMessage(ChatColor.YELLOW + "/apexac evidence <online-player> [limit]" + ChatColor.GRAY + " - recent evidence");
        if (sender.hasPermission("apexac.report")) sender.sendMessage(ChatColor.YELLOW + "/apexac report <online-player> [limit]" + ChatColor.GRAY + " - evidence report");
        if (sender.hasPermission("apexac.alerts")) sender.sendMessage(ChatColor.YELLOW + "/apexac alerts" + ChatColor.GRAY + " - alert configuration status");
    }

    private void sendInfo(CommandSender sender) {
        sender.sendMessage(prefix() + ChatColor.AQUA + "APEX AC diagnostics");
        for (Map.Entry<String, String> entry : diagnostics.collectSummary().entrySet()) {
            sender.sendMessage(ChatColor.GRAY + entry.getKey() + ": " + ChatColor.WHITE + entry.getValue());
        }
        sender.sendMessage(ChatColor.GRAY + "SQLite: " + (plugin.database() != null && plugin.database().isReady()
                ? ChatColor.GREEN + "ready" : ChatColor.YELLOW + "not ready / disabled"));
        sender.sendMessage(ChatColor.GRAY + "PacketEvents: " + (plugin.packetBridge() != null && plugin.packetBridge().isStarted()
                ? ChatColor.GREEN + "connected" : ChatColor.YELLOW + "unavailable"));
        sender.sendMessage(ChatColor.YELLOW + "Review-first alpha. Detection and enforcement require independent validation before production use.");
    }

    private void reload(CommandSender sender) {
        if (!plugin.configs().reloadAll()) {
            sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "reload-failed"));
            return;
        }
        plugin.applyReloadedSettings();
        sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "reload-success"));
        sender.sendMessage(ChatColor.GRAY + "Database and PacketEvents initialization changes require a server restart.");
    }

    private void debug(CommandSender sender, String[] args) {
        if (args.length != 2 || !(args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
            sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac debug <on|off>");
            return;
        }
        boolean enabled = args[1].equalsIgnoreCase("on");
        plugin.configs().setDebugEnabled(enabled);
        sender.sendMessage(prefix() + (enabled ? ChatColor.YELLOW + "Debug mode enabled." : ChatColor.YELLOW + "Debug mode disabled."));
    }

    private void sendChecks(CommandSender sender) {
        List<DetectionCheck> checks = plugin.checks().all();
        sender.sendMessage(prefix() + ChatColor.AQUA + "Implemented detection checks (" + checks.size() + "):");
        for (DetectionCheck check : checks) {
            ChatColor state = check.isEnabled() ? ChatColor.GREEN : ChatColor.GRAY;
            sender.sendMessage(state + check.id() + ChatColor.DARK_GRAY + " [" + check.category().name() + "] "
                    + (check.isEnabled() ? "enabled" : "disabled"));
        }
        sender.sendMessage(ChatColor.GRAY + "Unlisted planned checks are not implemented and cannot flag players.");
    }

    private void sendEvidence(CommandSender sender, String[] args) {
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(prefix() + ChatColor.RED + "Usage: /apexac evidence <online-player> [limit]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(prefix() + ChatColor.RED + "Player must be online for in-memory evidence lookup.");
            return;
        }
        int limit = 8;
        if (args.length == 3) {
            try { limit = Integer.parseInt(args[2]); }
            catch (NumberFormatException ignored) {
                sender.sendMessage(prefix() + ChatColor.RED + "Limit must be a number from 1 to 20.");
                return;
            }
        }
        if (limit < 1 || limit > 20) {
            sender.sendMessage(prefix() + ChatColor.RED + "Limit must be between 1 and 20.");
            return;
        }
        ViolationSnapshot snapshot = plugin.violations().snapshot(target.getUniqueId(), 60_000L);
        sender.sendMessage(prefix() + ChatColor.AQUA + "Evidence for " + target.getName()
                + ChatColor.GRAY + " | total VL: " + ChatColor.WHITE + String.format(Locale.ROOT, "%.2f", snapshot.totalViolationLevel())
                + ChatColor.GRAY + " | distinct checks: " + snapshot.distinctChecksInWindow());
        List<CheckSignal> signals = plugin.evidence().getRecent(target.getUniqueId(), limit);
        if (signals.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No recent in-memory evidence. Persistent database search is not exposed by this command yet.");
            return;
        }
        for (CheckSignal signal : signals) {
            sender.sendMessage(ChatColor.DARK_GRAY + "[" + signal.checkId() + "] " + ChatColor.GRAY
                    + "confidence=" + String.format(Locale.ROOT, "%.2f", signal.confidence())
                    + " +VL=" + String.format(Locale.ROOT, "%.2f", signal.violationAdded())
                    + " " + ChatColor.WHITE + signal.detail());
        }
    }

    private void sendAlertStatus(CommandSender sender) {
        var cfg = plugin.configs().get("alerts.yml");
        boolean enabled = cfg != null && cfg.getBoolean("enabled", false);
        var integrations = plugin.configs().get("integrations.yml");
        boolean discord = integrations != null && integrations.getBoolean("discord.enabled", false)
                && integrations.getBoolean("discord.send-alerts", false);
        sender.sendMessage(prefix() + ChatColor.AQUA + "Alert status");
        sender.sendMessage(ChatColor.GRAY + "Staff alerts: " + (enabled ? ChatColor.GREEN + "enabled" : ChatColor.RED + "disabled"));
        sender.sendMessage(ChatColor.GRAY + "Discord alerts: " + (discord ? ChatColor.GREEN + "enabled" : ChatColor.RED + "disabled"));
    }

    private boolean noPermission(CommandSender sender) {
        sender.sendMessage(MessageFormatter.formatWithPrefix(plugin.configs(), "no-permission"));
        return true;
    }

    private String prefix() { return MessageFormatter.getPrefix(plugin.configs()); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            if (sender.hasPermission("apexac.info")) { options.add("info"); options.add("status"); }
            if (sender.hasPermission("apexac.reload")) options.add("reload");
            if (sender.hasPermission("apexac.debug")) options.add("debug");
            if (sender.hasPermission("apexac.checks")) options.add("checks");
            if (sender.hasPermission("apexac.evidence")) options.add("evidence");
            if (sender.hasPermission("apexac.report")) options.add("report");
            if (sender.hasPermission("apexac.alerts")) options.add("alerts");
            return options.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("evidence") || args[0].equalsIgnoreCase("report"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) {
            return List.of("on", "off").stream().filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
