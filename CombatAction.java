package com.apexac;

import com.apexac.alert.AlertService;
import com.apexac.api.ApexAcAPI;
import com.apexac.check.CheckBootstrap;
import com.apexac.check.CheckManager;
import com.apexac.check.CheckRegistry;
import com.apexac.combat.CombatTrackerListener;
import com.apexac.combat.CombatTrackingService;
import com.apexac.command.ApexAcCommand;
import com.apexac.config.ConfigManager;
import com.apexac.diagnostics.DiagnosticsService;
import com.apexac.evidence.EvidenceService;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.listener.PlayerLifecycleListener;
import com.apexac.listener.RuntimeCleanupListener;
import com.apexac.mitigation.MitigationPolicy;
import com.apexac.movement.MovementTrackerListener;
import com.apexac.movement.MovementTrackingService;
import com.apexac.packet.PacketDrainTask;
import com.apexac.packet.PacketEventsBridge;
import com.apexac.packet.PacketLifecycleListener;
import com.apexac.packet.PacketObservationService;
import com.apexac.player.PlayerTracker;
import com.apexac.punishment.PunishmentManager;
import com.apexac.storage.DatabaseManager;
import com.apexac.violation.ViolationEngine;
import com.apexac.violation.ViolationPipeline;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/** Main lifecycle for the complete APEX AC monitoring/review pipeline. */
public final class ApexAcPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private PlayerTracker playerTracker;
    private CheckRegistry checkRegistry;
    private MitigationPolicy mitigationPolicy;
    private DiagnosticsService diagnosticsService;
    private MovementTrackingService movementTrackingService;
    private CombatTrackingService combatTrackingService;
    private PacketObservationService packetObservationService;
    private PacketEventsBridge packetEventsBridge;
    private PacketDrainTask packetDrainTask;
    private boolean packetIntegrationAvailable;
    private ViolationEngine violationEngine;
    private DatabaseManager databaseManager;
    private EvidenceService evidenceService;
    private AlertService alertService;
    private PunishmentManager punishmentManager;
    private ViolationPipeline violationPipeline;
    private CheckManager checkManager;
    private ApexAcAPI api;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        if (!configManager.loadAll()) {
            getLogger().severe("APEX AC could not load its required configuration files; disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        playerTracker = new PlayerTracker(configManager.getMaxHistorySamples());
        checkRegistry = new CheckRegistry();
        mitigationPolicy = new MitigationPolicy();
        diagnosticsService = new DiagnosticsService(this, configManager, checkRegistry);
        movementTrackingService = new MovementTrackingService(configManager.getMaxHistorySamples());
        combatTrackingService = new CombatTrackingService();
        packetObservationService = new PacketObservationService(512);

        var databaseCfg = configManager.get("database.yml");
        boolean databaseEnabled = databaseCfg != null && databaseCfg.getBoolean("enabled", true)
                && "sqlite".equalsIgnoreCase(databaseCfg.getString("type", "sqlite"));
        String databaseName = databaseCfg == null ? "data.db" : databaseCfg.getString("sqlite.file", "data.db");
        File databaseFile = resolveDataFile(databaseName);
        boolean retentionEnabled = databaseCfg != null && databaseCfg.getBoolean("retention.enabled", true);
        int retentionDays = retentionEnabled && databaseCfg != null
                ? databaseCfg.getInt("retention.days", 30) : 0;
        int maxPendingWrites = databaseCfg == null ? 2048 : databaseCfg.getInt("queue.max-pending-writes", 2048);
        String journalMode = databaseCfg == null ? "WAL" : databaseCfg.getString("sqlite.journal-mode", "WAL");
        int busyTimeoutMillis = databaseCfg == null ? 5000 : databaseCfg.getInt("sqlite.busy-timeout-ms", 5000);
        databaseManager = new DatabaseManager(this, databaseFile, databaseEnabled, retentionDays,
                maxPendingWrites, journalMode, busyTimeoutMillis);
        databaseManager.start();
        evidenceService = new EvidenceService(databaseManager);

        var integrations = configManager.get("integrations.yml");
        int webhookTimeout = integrations == null ? 5 : integrations.getInt("discord.timeout-seconds", 5);
        DiscordWebhookService discord = new DiscordWebhookService(getLogger(), webhookTimeout);
        alertService = new AlertService(this, configManager, discord);
        violationEngine = new ViolationEngine(configManager.get("config.yml").getDouble("violation-half-life-seconds", 30.0));
        punishmentManager = new PunishmentManager(this, configManager, violationEngine);
        violationPipeline = new ViolationPipeline(this, violationEngine, checkRegistry, evidenceService, alertService, punishmentManager);
        checkManager = CheckBootstrap.create(checkRegistry, configManager, violationPipeline);
        api = new ApexAcAPI(checkManager, movementTrackingService, combatTrackingService,
                violationEngine, evidenceService, violationPipeline);
        getServer().getServicesManager().register(ApexAcAPI.class, api, this, ServicePriority.Normal);

        applyReloadedSettings();
        registerListeners();
        if (!registerCommand()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        startPacketIntegration();

        for (Player player : getServer().getOnlinePlayers()) {
            playerTracker.getOrCreate(player);
            movementTrackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
            combatTrackingService.getOrCreate(player.getUniqueId());
        }

        getLogger().info("APEX AC enabled. Implemented checks: " + checkManager.all().size()
                + "; detection checks remain disabled unless explicitly enabled. Punishments default to REVIEW/off.");
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(
                new PlayerLifecycleListener(playerTracker, checkRegistry, mitigationPolicy), this);
        getServer().getPluginManager().registerEvents(new MovementTrackerListener(this, movementTrackingService), this);
        getServer().getPluginManager().registerEvents(new CombatTrackerListener(combatTrackingService, checkManager), this);
        getServer().getPluginManager().registerEvents(new PacketLifecycleListener(packetObservationService), this);
        getServer().getPluginManager().registerEvents(
                new RuntimeCleanupListener(violationEngine, alertService, punishmentManager), this);
    }

    private boolean registerCommand() {
        ApexAcCommand command = new ApexAcCommand(this, diagnosticsService);
        var registeredCommand = getCommand("apexac");
        if (registeredCommand == null) {
            getLogger().severe("The apexac command is missing from plugin.yml.");
            return false;
        }
        registeredCommand.setExecutor(command);
        registeredCommand.setTabCompleter(command);
        return true;
    }

    private void startPacketIntegration() {
        var packetConfig = configManager.get("integrations.yml");
        boolean packetEnabled = packetConfig == null || packetConfig.getBoolean("packetevents.enabled", true);
        if (!packetEnabled || !getServer().getPluginManager().isPluginEnabled("packetevents")) {
            getLogger().warning("PacketEvents is unavailable/disabled. Packet-dependent checks will remain unavailable.");
            return;
        }
        packetEventsBridge = new PacketEventsBridge(this, packetObservationService);
        if (packetEventsBridge.start()) {
            packetIntegrationAvailable = true;
            packetDrainTask = new PacketDrainTask(this, packetObservationService, checkManager);
            packetDrainTask.start();
            // Packet-backed checks are enabled only after the adapter is actually running.
            CheckBootstrap.applyEnabledStates(checkManager, configManager);
        } else {
            packetIntegrationAvailable = false;
            applyPacketDependencyGate();
        }
    }

    private File resolveDataFile(String configuredName) {
        String name = configuredName == null || configuredName.isBlank() ? "data.db" : configuredName;
        java.nio.file.Path root = getDataFolder().toPath().toAbsolutePath().normalize();
        java.nio.file.Path candidate = root.resolve(name).normalize();
        if (!candidate.startsWith(root)) {
            getLogger().warning("Database file path escaped the plugin data folder; using data.db.");
            candidate = root.resolve("data.db");
        }
        return candidate.toFile();
    }

    @Override
    public void onDisable() {
        if (packetDrainTask != null) packetDrainTask.stop();
        if (packetEventsBridge != null) packetEventsBridge.stop();
        packetIntegrationAvailable = false;
        if (databaseManager != null) databaseManager.close();
        if (packetObservationService != null) packetObservationService.clearAll();
        if (combatTrackingService != null) combatTrackingService.clearAll();
        if (movementTrackingService != null) movementTrackingService.clearAll();
        if (playerTracker != null) playerTracker.clearAll();
        if (checkManager != null) checkManager.clear();
        if (checkRegistry != null) checkRegistry.clearAll();
        if (violationEngine != null) violationEngine.clearAll();
        if (alertService != null) alertService.clear();
        if (punishmentManager != null) punishmentManager.clear();
        if (evidenceService != null) evidenceService.clearMemory();
    }

    public void applyReloadedSettings() {
        if (playerTracker != null) playerTracker.setMaxSamplesPerPlayer(configManager.getMaxHistorySamples());
        if (movementTrackingService != null) movementTrackingService.setHistoryCapacity(configManager.getMaxHistorySamples());
        if (violationEngine != null) {
            var cfg = configManager.get("config.yml");
            if (cfg != null) violationEngine.setHalfLifeSeconds(cfg.getDouble("violation-half-life-seconds", 30.0));
        }
        if (mitigationPolicy != null) {
            var cfg = configManager.get("mitigation.yml");
            mitigationPolicy.setMitigationActive(cfg != null && cfg.getBoolean("enabled", false));
            if (cfg != null) mitigationPolicy.setActivationThreshold(cfg.getDouble("activation-threshold", 10.0));
        }
        if (checkManager != null) {
            CheckBootstrap.applyEnabledStates(checkManager, configManager);
            applyPacketDependencyGate();
        }
    }

    private void applyPacketDependencyGate() {
        if (checkManager == null || packetIntegrationAvailable) return;
        checkManager.setEnabled("autoclicker", false);
        checkManager.setEnabled("packet-sanity", false);
        checkManager.setEnabled("timer", false);
    }

    public ConfigManager configs() { return configManager; }
    public PlayerTracker playerTracker() { return playerTracker; }
    public CheckRegistry checkRegistry() { return checkRegistry; }
    public MitigationPolicy mitigationPolicy() { return mitigationPolicy; }
    public DiagnosticsService diagnostics() { return diagnosticsService; }
    public MovementTrackingService movementTracking() { return movementTrackingService; }
    public CombatTrackingService combatTracking() { return combatTrackingService; }
    public PacketObservationService packetObservations() { return packetObservationService; }
    public ViolationEngine violations() { return violationEngine; }
    public EvidenceService evidence() { return evidenceService; }
    public CheckManager checks() { return checkManager; }
    public DatabaseManager database() { return databaseManager; }
    public AlertService alerts() { return alertService; }
    public PunishmentManager punishments() { return punishmentManager; }
    public PacketEventsBridge packetBridge() { return packetEventsBridge; }
    public ViolationPipeline violationPipeline() { return violationPipeline; }
    public ApexAcAPI api() { return api; }
}
