package com.apexac.check;

import com.apexac.check.impl.AutoClickerCheck;
import com.apexac.check.impl.MultiAuraCheck;
import com.apexac.check.impl.NoSwingCheck;
import com.apexac.check.impl.TimerCheck;
import com.apexac.check.impl.WallHitCheck;
import com.apexac.check.impl.PacketSanityCheck;
import com.apexac.check.impl.ReachCheck;
import com.apexac.config.ConfigManager;
import com.apexac.violation.ViolationPipeline;

/** Registers only implemented checks. Planned-but-unimplemented checks are not represented as fake entries. */
public final class CheckBootstrap {
    private CheckBootstrap() { }

    public static CheckManager create(CheckRegistry registry, ConfigManager configs, ViolationPipeline pipeline) {
        CheckManager manager = new CheckManager(registry);
        var modules = configs.get("checks.yml");
        var combat = configs.get("combat.yml");
        var movement = configs.get("movement.yml");
        boolean combatModule = modules != null && modules.getBoolean("modules.combat.enabled", false);
        boolean movementModule = modules != null && modules.getBoolean("modules.movement.enabled", false);
        boolean packetModule = modules != null && modules.getBoolean("modules.packets.enabled", false);
        boolean combatMaster = combatModule && combat != null && combat.getBoolean("enabled", false);
        boolean movementMaster = movementModule && movement != null && movement.getBoolean("enabled", false);
        manager.register(new ReachCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.reach.enabled", false));
        manager.register(new AutoClickerCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.autoclicker.enabled", false));
        manager.register(new NoSwingCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.noswing.enabled", false));
        manager.register(new MultiAuraCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.multiaura.enabled", false));
        manager.register(new WallHitCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.wallhit.enabled", false));
        manager.register(new PacketSanityCheck(pipeline::accept), movementMaster && packetModule
                && movement.getBoolean("checks.packet-sanity.enabled", false));
        manager.register(new TimerCheck(pipeline::accept), movementMaster && packetModule
                && movement.getBoolean("checks.timer.enabled", false));
        return manager;
    }

    public static void applyEnabledStates(CheckManager manager, ConfigManager configs) {
        var modules = configs.get("checks.yml");
        var combat = configs.get("combat.yml");
        var movement = configs.get("movement.yml");
        boolean combatModule = modules != null && modules.getBoolean("modules.combat.enabled", false);
        boolean movementModule = modules != null && modules.getBoolean("modules.movement.enabled", false);
        boolean packetModule = modules != null && modules.getBoolean("modules.packets.enabled", false);
        boolean combatMaster = combatModule && combat != null && combat.getBoolean("enabled", false);
        boolean movementMaster = movementModule && movement != null && movement.getBoolean("enabled", false);
        manager.setEnabled("reach", combatMaster && combat.getBoolean("checks.reach.enabled", false));
        manager.setEnabled("autoclicker", combatMaster && combat.getBoolean("checks.autoclicker.enabled", false));
        manager.setEnabled("noswing", combatMaster && combat.getBoolean("checks.noswing.enabled", false));
        manager.setEnabled("multiaura", combatMaster && combat.getBoolean("checks.multiaura.enabled", false));
        manager.setEnabled("wallhit", combatMaster && combat.getBoolean("checks.wallhit.enabled", false));
        manager.setEnabled("packet-sanity", movementMaster && packetModule
                && movement.getBoolean("checks.packet-sanity.enabled", false));
        manager.setEnabled("timer", movementMaster && packetModule
                && movement.getBoolean("checks.timer.enabled", false));
    }
}
