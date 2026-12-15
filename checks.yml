package com.apexac.diagnostics;

import com.apexac.check.Check;
import com.apexac.check.CheckRegistry;
import com.apexac.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class DiagnosticsService {
    private static final List<String> KNOWN_OPTIONAL_PLUGINS = List.of("ProtocolLib", "PacketEvents", "PlaceholderAPI");
    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final CheckRegistry checkRegistry;

    public DiagnosticsService(JavaPlugin plugin, ConfigManager configManager, CheckRegistry checkRegistry) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.checkRegistry = Objects.requireNonNull(checkRegistry, "checkRegistry");
    }

    public Map<String, String> collectSummary() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("pluginVersion", plugin.getPluginMeta().getVersion());
        info.put("serverVersion", Bukkit.getVersion());
        info.put("javaVersion", System.getProperty("java.version", "unknown"));
        info.put("trackedPlayers", "" + Bukkit.getOnlinePlayers().size());
        info.put("registeredChecks", String.valueOf(checkRegistry.all().size()));
        info.put("enabledConfigModules", String.join(", ", getEnabledConfigModules()));
        info.put("detectedDependencies", String.join(", ", detectDependencies()));
        info.put("debugEnabled", String.valueOf(configManager.isDebugEnabled()));
        return info;
    }

    public List<String> detectDependencies() {
        List<String> found = new ArrayList<>();
        PluginManager pm = Bukkit.getPluginManager();
        for (String name : KNOWN_OPTIONAL_PLUGINS) {
            Plugin target = pm.getPlugin(name);
            if (target != null && target.isEnabled()) found.add(target.getName() + " (" + target.getPluginMeta().getVersion() + ")");
        }
        return found.isEmpty() ? List.of("none") : List.copyOf(found);
    }

    public List<String> getEnabledConfigModules() {
        List<String> enabled = new ArrayList<>();
        FileConfiguration checksCfg = configManager.get("checks.yml");
        if (checksCfg != null) {
            ConfigurationSection section = checksCfg.getConfigurationSection("modules");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    if (checksCfg.getBoolean("modules." + key + ".enabled", false)) enabled.add(key);
                }
            }
        }
        for (Check check : checkRegistry.all()) if (check.isEnabled()) enabled.add("check:" + check.id());
        return enabled.isEmpty() ? List.of("none") : List.copyOf(enabled);
    }
}
