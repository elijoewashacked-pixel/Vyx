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
    /** Block ESP has its own range; this is separate from entity ESP render distance. */
    public static int blockEspRange = 128;
    public static int renderDistance = 48;
    /** Draw block-target tracers using the same color as the corresponding outline. */
    public static boolean blockEspTracers = true;

    /** Named Block ESP colors. The final entry is animated Rainbow. */
    public static final String[] BLOCK_ESP_COLOR_NAMES = {
            "Cyan", "Red", "Green", "Yellow", "Purple", "Orange", "White", "Rainbow"
    };
    public static final int[] BLOCK_ESP_COLORS = {
            0xFF38D9FF, 0xFFFF5555, 0xFF55DD77, 0xFFFFD34E,
            0xFFB58CFF, 0xFFFF9B45, 0xFFFFFFFF
    };
    public static int blockEspColorMode = 0;

    public static float speedMultiplier = 1.35f;
    public static double highJumpVelocity = 0.72;
    public static float flySpeed = 0.08f;
    public static float freecamSpeed = 0.65f;
    public static float noSlowMultiplier = 1.0f;
    public static float velocityMultiplier = 0.0f;

    public static double reachDistance = 6.0;
    public static double auraRange = 4.2;
    public static int auraDelayTicks = 2;
    public static int autoClickerDelayTicks = 2;
    public static float attackCooldownThreshold = 0.92f;
    public static float aimAssistStrength = 0.075f;
    public static float aimAssistFov = 28.0f;
    public static double aimAssistRange = 6.0;

    // HUD customization (ARGB accent, 0=Sleek, 1=Minimal, 2=Neon, 3=Compact).
    public static int hudAccentColor = 0xFF55DDF5;
    public static int hudStyle = 0;
    public static boolean hudAnimations = true;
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
        add("Freecam", "Move the camera independently while your player stays in place (F6)", ModuleCategory.MOVEMENT);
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
        add("Block ESP", "Outline selected blocks in range; choose blocks in this tab", ModuleCategory.BLOCKS);
        add("Fullbright", "Apply extended client gamma (shader compatibility varies)", ModuleCategory.VISUALS);
        add("Tracers", "Draw camera lines to entities and selected block targets; enable Block Lines in the Block ESP tab", ModuleCategory.VISUALS);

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

    public static String blockEspColorName() {
        int mode = Math.max(0, Math.min(BLOCK_ESP_COLOR_NAMES.length - 1, blockEspColorMode));
        return BLOCK_ESP_COLOR_NAMES[mode];
    }

    public static int currentBlockEspColor() {
        if (blockEspColorMode >= BLOCK_ESP_COLORS.length) {
            return rainbowColor(System.nanoTime() / 8_000_000_000.0);
        }
        int mode = Math.max(0, Math.min(BLOCK_ESP_COLORS.length - 1, blockEspColorMode));
        return BLOCK_ESP_COLORS[mode];
    }

    private static int rainbowColor(double phase) {
        double hue = phase - Math.floor(phase);
        double scaled = hue * 6.0;
        int sector = (int) scaled;
        double fraction = scaled - sector;
        int rising = (int) Math.round(fraction * 255.0);
        int falling = 255 - rising;
        int red, green, blue;
        switch (sector) {
            case 0 -> { red = 255; green = rising; blue = 0; }
            case 1 -> { red = falling; green = 255; blue = 0; }
            case 2 -> { red = 0; green = 255; blue = rising; }
            case 3 -> { red = 0; green = falling; blue = 255; }
            case 4 -> { red = rising; green = 0; blue = 255; }
            default -> { red = 255; green = 0; blue = falling; }
        }
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    public static List<Module> all() { return List.copyOf(MODULES); }
    public static List<Module> in(ModuleCategory category) {
        return MODULES.stream().filter(module -> module.category() == category).toList();
    }
    public static Module get(String name) {
        return MODULES.stream().filter(module -> module.name().equals(name)).findFirst().orElse(null);
    }
}
