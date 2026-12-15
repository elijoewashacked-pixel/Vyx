package com.apex.client.module;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

public final class ModuleRegistry {
    private static final List<Module> MODULES = new ArrayList<>();
    public static int blockEspColor = 0xFF38D9FF;
    public static int entityEspColor = 0xFFFF4D9D;
    public static float outlineWidth = 2.0f;
    public static int renderDistance = 48;
    public static int triggerDelayMin = 35;
    public static int triggerDelayMax = 95;
    public static final Set<String> selectedBlocks = new LinkedHashSet<>(List.of(
            "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest",
            "minecraft:barrel", "minecraft:shulker_box", "minecraft:hopper",
            "minecraft:spawner", "minecraft:ancient_debris", "minecraft:diamond_ore",
            "minecraft:emerald_ore", "minecraft:gold_ore"
    ));

    static {
        add("Fly", "Free vertical movement", ModuleCategory.MOVEMENT);
        add("Speed", "Increase horizontal movement", ModuleCategory.MOVEMENT);
        add("High Jump", "Enhanced jump height", ModuleCategory.MOVEMENT);
        add("Spider", "Climb vertical surfaces", ModuleCategory.MOVEMENT);
        add("NoFall", "Suppress fall damage", ModuleCategory.MOVEMENT);
        add("BoatFly", "Control boat flight", ModuleCategory.MOVEMENT);
        add("Step", "Step up blocks", ModuleCategory.MOVEMENT);
        add("Jesus", "Walk across liquid surfaces", ModuleCategory.MOVEMENT);
        add("AutoSprint", "Automatically sprint while moving", ModuleCategory.MOVEMENT);

        add("Reach", "Extended entity interaction range", ModuleCategory.COMBAT);
        add("TriggerBot", "Attack the entity under the crosshair", ModuleCategory.COMBAT);
        add("AutoClicker", "Configurable attack input repeat", ModuleCategory.COMBAT);
        add("Aim Assist", "Smoothly adjust aim toward a target", ModuleCategory.COMBAT);
        add("Velocity", "Adjust incoming knockback", ModuleCategory.COMBAT);
        add("KillAura", "Automatically attack nearby targets", ModuleCategory.COMBAT);

        add("ESP", "Highlight entities", ModuleCategory.VISUALS);
        add("Block ESP", "Highlight selected block types", ModuleCategory.VISUALS);
        add("Fullbright", "Increase world visibility", ModuleCategory.VISUALS);
        add("Tracers", "Draw target direction lines", ModuleCategory.VISUALS);

        add("FastPlace", "Reduce block placement delay", ModuleCategory.PLAYER);
        add("FastBreak", "Reduce block breaking delay", ModuleCategory.PLAYER);
        add("NoSlow", "Reduce movement slowdown", ModuleCategory.PLAYER);
        add("AntiHunger", "Reduce sprint and movement exhaustion", ModuleCategory.PLAYER);

        add("Xray", "Show selected valuable blocks", ModuleCategory.WORLD);
        add("Container ESP", "Highlight storage blocks", ModuleCategory.WORLD);
    }
    private static void add(String name, String description, ModuleCategory category) {
        MODULES.add(new Module(name, description, category));
    }
    public static List<Module> all() { return List.copyOf(MODULES); }
    public static List<Module> in(ModuleCategory category) {
        return MODULES.stream().filter(m -> m.category() == category).toList();
    }
    public static Module get(String name) {
        return MODULES.stream().filter(m -> m.name().equals(name)).findFirst().orElse(null);
    }
}
