package com.apex.client.config;

import com.apex.client.module.Module;
import com.apex.client.module.ModuleRegistry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Minecraft.getInstance().gameDirectory.toPath().resolve("config/apex-client.json");
    private ClientConfig() {}

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            JsonObject root = new JsonObject();
            JsonObject modules = new JsonObject();
            for (Module module : ModuleRegistry.all()) modules.addProperty(module.name(), module.enabled());
            root.add("modules", modules);
            root.addProperty("blockEspColor", ModuleRegistry.blockEspColor);
            root.addProperty("blockEspColorMode", ModuleRegistry.blockEspColorMode);
            root.addProperty("blockEspRange", ModuleRegistry.blockEspRange);
            root.addProperty("blockEspTracers", ModuleRegistry.blockEspTracers);
            root.addProperty("entityEspColor", ModuleRegistry.entityEspColor);
            root.addProperty("outlineWidth", ModuleRegistry.outlineWidth);
            root.addProperty("renderDistance", ModuleRegistry.renderDistance);
            root.addProperty("triggerDelayMin", ModuleRegistry.triggerDelayMin);
            root.addProperty("triggerDelayMax", ModuleRegistry.triggerDelayMax);
            root.addProperty("containerEspColor", ModuleRegistry.containerEspColor);
            root.addProperty("speedMultiplier", ModuleRegistry.speedMultiplier);
            root.addProperty("highJumpVelocity", ModuleRegistry.highJumpVelocity);
            root.addProperty("flySpeed", ModuleRegistry.flySpeed);
            root.addProperty("freecamSpeed", ModuleRegistry.freecamSpeed);
            root.addProperty("noSlowMultiplier", ModuleRegistry.noSlowMultiplier);
            root.addProperty("velocityMultiplier", ModuleRegistry.velocityMultiplier);
            root.addProperty("reachDistance", ModuleRegistry.reachDistance);
            root.addProperty("auraRange", ModuleRegistry.auraRange);
            root.addProperty("auraDelayTicks", ModuleRegistry.auraDelayTicks);
            root.addProperty("autoClickerDelayTicks", ModuleRegistry.autoClickerDelayTicks);
            root.addProperty("attackCooldownThreshold", ModuleRegistry.attackCooldownThreshold);
            root.addProperty("aimAssistStrength", ModuleRegistry.aimAssistStrength);
            root.addProperty("aimAssistFov", ModuleRegistry.aimAssistFov);
            root.addProperty("aimAssistRange", ModuleRegistry.aimAssistRange);
            root.addProperty("hudAccentColor", ModuleRegistry.hudAccentColor);
            root.addProperty("hudStyle", ModuleRegistry.hudStyle);
            root.addProperty("hudAnimations", ModuleRegistry.hudAnimations);
            root.addProperty("fullbrightGamma", ModuleRegistry.fullbrightGamma);
            root.add("selectedBlocks", GSON.toJsonTree(ModuleRegistry.selectedBlocks));
            Files.writeString(FILE, GSON.toJson(root));
        } catch (IOException exception) {
            System.err.println("[Apex] Could not save config: " + exception.getMessage());
        }
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            JsonObject modules = root.getAsJsonObject("modules");
            if (modules != null) for (Module module : ModuleRegistry.all()) {
                if (modules.has(module.name())) module.setEnabled(modules.get(module.name()).getAsBoolean());
            }
            if (root.has("blockEspColor")) ModuleRegistry.blockEspColor = root.get("blockEspColor").getAsInt();
            if (root.has("blockEspColorMode")) ModuleRegistry.blockEspColorMode = root.get("blockEspColorMode").getAsInt();
            if (root.has("blockEspRange")) ModuleRegistry.blockEspRange = root.get("blockEspRange").getAsInt();
            if (root.has("blockEspTracers")) ModuleRegistry.blockEspTracers = root.get("blockEspTracers").getAsBoolean();
            if (root.has("entityEspColor")) ModuleRegistry.entityEspColor = root.get("entityEspColor").getAsInt();
            if (root.has("outlineWidth")) ModuleRegistry.outlineWidth = root.get("outlineWidth").getAsFloat();
            if (root.has("renderDistance")) ModuleRegistry.renderDistance = root.get("renderDistance").getAsInt();
            if (root.has("triggerDelayMin")) ModuleRegistry.triggerDelayMin = root.get("triggerDelayMin").getAsInt();
            if (root.has("triggerDelayMax")) ModuleRegistry.triggerDelayMax = root.get("triggerDelayMax").getAsInt();
            if (root.has("containerEspColor")) ModuleRegistry.containerEspColor = root.get("containerEspColor").getAsInt();
            if (root.has("speedMultiplier")) ModuleRegistry.speedMultiplier = root.get("speedMultiplier").getAsFloat();
            if (root.has("highJumpVelocity")) ModuleRegistry.highJumpVelocity = root.get("highJumpVelocity").getAsDouble();
            if (root.has("flySpeed")) ModuleRegistry.flySpeed = root.get("flySpeed").getAsFloat();
            if (root.has("freecamSpeed")) ModuleRegistry.freecamSpeed = root.get("freecamSpeed").getAsFloat();
            if (root.has("noSlowMultiplier")) ModuleRegistry.noSlowMultiplier = root.get("noSlowMultiplier").getAsFloat();
            if (root.has("velocityMultiplier")) ModuleRegistry.velocityMultiplier = root.get("velocityMultiplier").getAsFloat();
            if (root.has("reachDistance")) ModuleRegistry.reachDistance = root.get("reachDistance").getAsDouble();
            if (root.has("auraRange")) ModuleRegistry.auraRange = root.get("auraRange").getAsDouble();
            if (root.has("auraDelayTicks")) ModuleRegistry.auraDelayTicks = root.get("auraDelayTicks").getAsInt();
            if (root.has("autoClickerDelayTicks")) ModuleRegistry.autoClickerDelayTicks = root.get("autoClickerDelayTicks").getAsInt();
            if (root.has("attackCooldownThreshold")) ModuleRegistry.attackCooldownThreshold = root.get("attackCooldownThreshold").getAsFloat();
            if (root.has("aimAssistStrength")) ModuleRegistry.aimAssistStrength = root.get("aimAssistStrength").getAsFloat();
            if (root.has("aimAssistFov")) ModuleRegistry.aimAssistFov = root.get("aimAssistFov").getAsFloat();
            if (root.has("aimAssistRange")) ModuleRegistry.aimAssistRange = root.get("aimAssistRange").getAsDouble();
            if (root.has("hudAccentColor")) ModuleRegistry.hudAccentColor = root.get("hudAccentColor").getAsInt();
            if (root.has("hudStyle")) ModuleRegistry.hudStyle = root.get("hudStyle").getAsInt();
            if (root.has("hudAnimations")) ModuleRegistry.hudAnimations = root.get("hudAnimations").getAsBoolean();
            if (root.has("fullbrightGamma")) ModuleRegistry.fullbrightGamma = root.get("fullbrightGamma").getAsDouble();

            // Sanitize persisted values, including older configs that used the stronger
            // pre-smoothing aim-assist default.
            ModuleRegistry.hudStyle = Math.max(0, Math.min(3, ModuleRegistry.hudStyle));
            ModuleRegistry.blockEspColorMode = Math.max(0, Math.min(ModuleRegistry.BLOCK_ESP_COLOR_NAMES.length - 1, ModuleRegistry.blockEspColorMode));
            ModuleRegistry.blockEspRange = Math.max(16, Math.min(128, ModuleRegistry.blockEspRange));
            ModuleRegistry.freecamSpeed = Math.max(0.1f, Math.min(3.0f, ModuleRegistry.freecamSpeed));
            ModuleRegistry.aimAssistStrength = Math.max(0.025f, Math.min(0.09f, ModuleRegistry.aimAssistStrength));
            ModuleRegistry.fullbrightGamma = Math.max(1.0, Math.min(15.0, ModuleRegistry.fullbrightGamma));
            ModuleRegistry.triggerDelayMin = Math.max(1, Math.min(20, ModuleRegistry.triggerDelayMin));
            ModuleRegistry.triggerDelayMax = Math.max(ModuleRegistry.triggerDelayMin,
                    Math.min(20, ModuleRegistry.triggerDelayMax));
            if (root.has("selectedBlocks")) {
                ModuleRegistry.selectedBlocks.clear();
                root.getAsJsonArray("selectedBlocks").forEach(v -> ModuleRegistry.selectedBlocks.add(v.getAsString()));
            }
        } catch (Exception exception) {
            System.err.println("[Apex] Could not load config: " + exception.getMessage());
        }
    }
}
