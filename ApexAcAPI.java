package com.apex.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Compact animated active-module HUD. */
final class ApexHud {
    private ApexHud() { }

    static void render(GuiGraphics graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui) return;

        String[] active = ApexClient.activeModuleNames();
        int x = 12;
        int y = 12;
        int width = 132;
        int rowHeight = 14;
        int height = 25 + active.length * rowHeight;
        int accent = accentColor(System.currentTimeMillis());

        rounded(graphics, x - 1, y - 1, width + 2, height + 2, 7, withAlpha(accent, 150));
        rounded(graphics, x, y, width, height, 6, 0xD90C1421);
        graphics.fill(x + 8, y + 7, x + 10, y + 18, accent);
        graphics.drawString(client.font, Component.literal("APEX CLIENT"), x + 16, y + 8, 0xFFF3F7FF);
        graphics.drawString(client.font, Component.literal("ACTIVE  " + active.length), x + 16, y + 19,
                0xFF8D9CB2);

        int textY = y + 31;
        for (String name : active) {
            graphics.fill(x + 9, textY + 3, x + 13, textY + 7, accent);
            graphics.drawString(client.font, Component.literal(name), x + 19, textY, 0xFFE4ECF8);
            textY += rowHeight;
        }
    }

    private static int accentColor(long now) {
        float hue = (now % 16000L) / 16000.0f;
        float h = hue * 6.0f;
        int sector = (int) h;
        float f = h - sector;
        float p = 0.28f;
        float q = 1.0f - 0.72f * f;
        float t = 1.0f - 0.72f * (1.0f - f);
        float r, g, b;
        switch (sector) {
            case 0 -> { r = 1.0f; g = t; b = p; }
            case 1 -> { r = q; g = 1.0f; b = p; }
            case 2 -> { r = p; g = 1.0f; b = t; }
            case 3 -> { r = p; g = q; b = 1.0f; }
            case 4 -> { r = t; g = p; b = 1.0f; }
            default -> { r = 1.0f; g = p; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    private static void rounded(GuiGraphics graphics, int x, int y, int width, int height,
                                int radius, int color) {
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        graphics.fill(x + r, y, x + width - r, y + height, color);
        graphics.fill(x, y + r, x + width, y + height - r, color);
        for (int row = 0; row < r; row++) {
            int dy = r - row;
            int inset = r - (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            graphics.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
            graphics.fill(x + inset, y + height - row - 1, x + width - inset, y + height - row, color);
        }
    }
}
