package com.apex.client;

import com.apex.client.module.Module;
import com.apex.client.module.ModuleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

public final class ApexHud {
    private ApexHud() {}

    public static void register() {
        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("apex", "active_modules"), ApexHud::render);
    }

    private static void render(GuiGraphics graphics, net.minecraft.client.DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui || client.player == null) return;
        int y = 12;
        graphics.fill(10, 10, 142, 28, 0xA9101725);
        graphics.drawString(client.font, "APEX 0.5.0", 17, 16, 0xFF55DDF5, false);
        y += 16;
        for (Module module : ModuleRegistry.all()) {
            if (!module.enabled()) continue;
            int width = client.font.width(module.name()) + 18;
            graphics.fill(10, y, 10 + width, y + 16, 0xA9101725);
            graphics.fill(10, y, 12, y + 16, 0xFF55DDF5);
            graphics.drawString(client.font, module.name(), 17, y + 4, 0xFFF3F7FC, false);
            y += 18;
            if (y > client.getWindow().getGuiScaledHeight() - 20) break;
        }
    }
}
