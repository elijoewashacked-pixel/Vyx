package com.apex.client.module;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ModuleRegistry {
    private static final List<Module> MODULES = new ArrayList<>();

    public static int blockEspColor = 0xFF38D9FF;
    public static int entityEspColor = 0xFFFF4D9D;
    public static int containerEspColor = 0xFFFFC857;
    public static float outlineWidth = 2.0f;
    public static int renderDistance = 48;

    public static float speedMultiplier = 1.35f;
    public static double highJumpVelocity = 0.72;
    public static float flySpeed = 0.08f;
    public static float noSlowMultiplier = 1.0f;
    public static float velocityMultiplier = 0.0f;

    public static double reachDistance = 6.0;
    public static double auraRange = 4.2;
    public static int auraDelayTicks = 2;
    public static int autoClickerDelayTicks = 2;
    public static float attackCooldownThreshold = 0.92f;
    // Conservative camera adjustment per tick; aim assist eases toward the target
    // and applies a small per-tick angular cap to avoid abrupt camera snaps.
    public static float aimAssistStrength = 0.075f;
    public static float aimAssistFov = 28.0f;
    public static double aimAssistRange = 6.0;

    // HUD customization (ARGB accent, 0=Sleek, 1=Minimal, 2=Neon, 3=Compact).
    public static int hudAccentColor = 0xFF55DDF5;
    public static int hudStyle = 0;
    public static boolean hudAnimations = true;

    // Vanilla gamma stops at 1.0. Extended gamma uses a client-side value up to 15.0.
    public static double fullbrightGamma = 15.0;

    public static int triggerDelayMin = 1;
    public static int triggerDelayMax = 3;

    public static final Set<String> selectedBlocks = new LinkedHashSet<>(List.of(
            "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest",
            "minecraft:barrel", "minecraft:shulker_box", "minecraft:hopper",
            "minecraft:spawner", "minecraft:ancient_debris", "minecraft:diamond_ore",
            "minecraft:emerald_ore", "minecraft:gold_ore", "minecraft:iron_ore",
            "minecraft:deepslate_diamond_ore", "minecraft:deepslate_emerald_ore",
            "minecraft:deepslate_gold_ore", "minecraft:deepslate_iron_ore",
            "minecraft:nether_gold_ore", "minecraft:nether_quartz_ore"
    ));

    static {
        add("Fly", "Enable client flight; multiplayer servers may reject it", ModuleCategory.MOVEMENT);
        add("Speed", "Increase the local movement-speed attribute", ModuleCategory.MOVEMENT);
        add("High Jump", "Jump with increased upward velocity", ModuleCategory.MOVEMENT);
        add("Spider", "Climb while pressing into a wall", ModuleCategory.MOVEMENT);
        add("NoFall", "Suppress local fall-damage state; servers may still apply damage", ModuleCategory.MOVEMENT);
        add("BoatFly", "Apply vertical movement to boats", ModuleCategory.MOVEMENT);
        add("Step", "Step up one-block ledges", ModuleCategory.MOVEMENT);
        add("Jesus", "Stay buoyant at the water surface", ModuleCategory.MOVEMENT);
        add("AutoSprint", "Automatically sprint while moving", ModuleCategory.MOVEMENT);

        add("Reach", "Increase client entity and block interaction range", ModuleCategory.COMBAT);
        add("TriggerBot", "Crosshair-triggered test attacks with line-of-sight and cooldown checks", ModuleCategory.COMBAT);
        add("AutoClicker", "Repeat attacks while attack is held", ModuleCategory.COMBAT);
        add("Aim Assist", "Smoothly aim toward nearby living entities", ModuleCategory.COMBAT);
        add("Velocity", "Scale incoming player knockback on all axes", ModuleCategory.COMBAT);
        add("KillAura", "Automatically attack nearby living entities", ModuleCategory.COMBAT);

        add("ESP", "Outline living entities and draw boxes", ModuleCategory.VISUALS);
        add("Block ESP", "Outline any registered block selected in the Block ESP tab", ModuleCategory.BLOCKS);
        add("Fullbright", "Apply extended client gamma (shader compatibility varies)", ModuleCategory.VISUALS);
        add("Tracers", "Draw camera lines to entities and cached Block ESP targets", ModuleCategory.VISUALS);

        add("FastPlace", "Remove the client item-use delay", ModuleCategory.PLAYER);
        add("FastBreak", "Increase local mining speed and clear break delay", ModuleCategory.PLAYER);
        add("NoSlow", "Remove the client item-use movement and sprint penalty", ModuleCategory.PLAYER);
        add("AntiHunger", "Clear local exhaustion; multiplayer hunger is server-authoritative", ModuleCategory.PLAYER);

        add("Xray", "Highlight loaded ore blocks through walls (outline-only)", ModuleCategory.WORLD);
        add("Container ESP", "Outline loaded storage containers", ModuleCategory.WORLD);
    }

    private static void add(String name, String description, ModuleCategory category) {
        MODULES.add(new Module(name, description, category));
    }

    public static List<Module> all() { return List.copyOf(MODULES); }
    public static List<Module> in(ModuleCategory category) {
        return MODULES.stream().filter(module -> module.category() == category).toList();
    }
    public static Module get(String name) {
        return MODULES.stream().filter(module -> module.name().equals(name)).findFirst().orElse(null);
    }
}
