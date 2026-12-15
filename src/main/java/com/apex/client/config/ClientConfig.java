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
            root.addProperty("entityEspColor", ModuleRegistry.entityEspColor);
            root.addProperty("outlineWidth", ModuleRegistry.outlineWidth);
            root.addProperty("renderDistance", ModuleRegistry.renderDistance);
            root.addProperty("triggerDelayMin", ModuleRegistry.triggerDelayMin);
            root.addProperty("triggerDelayMax", ModuleRegistry.triggerDelayMax);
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
            if (root.has("entityEspColor")) ModuleRegistry.entityEspColor = root.get("entityEspColor").getAsInt();
            if (root.has("outlineWidth")) ModuleRegistry.outlineWidth = root.get("outlineWidth").getAsFloat();
            if (root.has("renderDistance")) ModuleRegistry.renderDistance = root.get("renderDistance").getAsInt();
            if (root.has("triggerDelayMin")) ModuleRegistry.triggerDelayMin = root.get("triggerDelayMin").getAsInt();
            if (root.has("triggerDelayMax")) ModuleRegistry.triggerDelayMax = root.get("triggerDelayMax").getAsInt();
            if (root.has("selectedBlocks")) {
                ModuleRegistry.selectedBlocks.clear();
                root.getAsJsonArray("selectedBlocks").forEach(v -> ModuleRegistry.selectedBlocks.add(v.getAsString()));
            }
        } catch (Exception exception) {
            System.err.println("[Apex] Could not load config: " + exception.getMessage());
        }
    }
}
