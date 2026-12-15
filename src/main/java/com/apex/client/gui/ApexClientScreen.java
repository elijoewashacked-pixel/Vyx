package com.apex.client.gui;

import com.apex.client.config.ClientConfig;
import com.apex.client.module.Module;
import com.apex.client.module.ModuleCategory;
import com.apex.client.module.ModuleRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class ApexClientScreen extends Screen {
    private ModuleCategory selected = ModuleCategory.MOVEMENT;
    private final List<Row> rows = new ArrayList<>();
    private int panelX, panelY, panelW, panelH;
    private record Row(Module module, int x, int y, int w, int h) {}

    public ApexClientScreen() { super(Component.literal("Apex Client")); }

    @Override
    protected void init() {
        panelW = Math.min(680, width - 32);
        panelH = Math.min(430, height - 32);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        rows.clear();
        g.fill(0, 0, width, height, 0x99040810);
        rounded(g, panelX, panelY, panelX + panelW, panelY + panelH, 0xF0111725);
        rounded(g, panelX, panelY, panelX + panelW, panelY + 54, 0xFF151F31);
        g.drawString(font, "APEX", panelX + 22, panelY + 17, 0xFFFFFFFF, false);
        g.drawString(font, "CLIENT  /  0.5.0 ALPHA", panelX + 82, panelY + 19, 0xFF55DDF5, false);
        g.drawString(font, "RIGHT SHIFT  ·  CLOSE", panelX + panelW - 160, panelY + 20, 0xFF8794A8, false);

        int sideX = panelX + 16;
        int sideY = panelY + 70;
        for (ModuleCategory category : ModuleCategory.values()) {
            int color = category == selected ? 0xFF253A55 : 0xFF172131;
            rounded(g, sideX, sideY, sideX + 132, sideY + 30, color);
            g.drawString(font, category.title, sideX + 12, sideY + 10, category == selected ? 0xFF65E4FF : 0xFFB4C0D0, false);
            sideY += 38;
        }

        int contentX = panelX + 164;
        int contentY = panelY + 72;
        int colW = (panelW - 190) / 2;
        int index = 0;
        for (Module module : ModuleRegistry.in(selected)) {
            int col = index % 2;
            int row = index / 2;
            int x = contentX + col * (colW + 10);
            int y = contentY + row * 62;
            rounded(g, x, y, x + colW, y + 52, module.enabled() ? 0xFF20394A : 0xFF1A2535);
            g.drawString(font, module.name(), x + 12, y + 9, 0xFFF3F7FC, false);
            String desc = module.description();
            if (font.width(desc) > colW - 24) desc = font.plainSubstrByWidth(desc, colW - 30) + "…";
            g.drawString(font, desc, x + 12, y + 27, 0xFF9AA9BC, false);
            rounded(g, x + colW - 42, y + 17, x + colW - 14, y + 34, module.enabled() ? 0xFF55DDF5 : 0xFF455166);
            g.fill(x + colW - (module.enabled() ? 24 : 40), y + 19, x + colW - (module.enabled() ? 16 : 32), y + 32, 0xFFFFFFFF);
            rows.add(new Row(module, x, y, colW, 52));
            index++;
        }
        if (selected == ModuleCategory.VISUALS) {
            int settingsY = panelY + panelH - 116;
            g.drawString(font, "BLOCK ESP SETTINGS", contentX, settingsY, 0xFF65DDF5, false);
            g.drawString(font, "Color", contentX, settingsY + 18, 0xFFB9C7D8, false);
            g.drawString(font, "Outline: " + String.format(java.util.Locale.ROOT, "%.1f", ModuleRegistry.outlineWidth), contentX + 82, settingsY + 18, 0xFFFFFFFF, false);
            g.drawString(font, "Range: " + ModuleRegistry.renderDistance + "m", contentX + 245, settingsY + 18, 0xFFFFFFFF, false);
            g.drawString(font, "Block list (click to cycle):", contentX, settingsY + 40, 0xFFB9C7D8, false);
            String[] blockNames = {"chest", "barrel", "ender_chest", "shulker_box", "spawner", "diamond_ore", "ancient_debris"};
            int bx = contentX;
            for (String block : blockNames) {
                boolean active = ModuleRegistry.selectedBlocks.contains("minecraft:" + block);
                String label = (active ? "[x] " : "[ ] ") + block;
                g.drawString(font, label, bx, settingsY + 58, active ? 0xFF66E6B9 : 0xFF8997AA, false);
                bx += font.width(label) + 14;
                if (bx > panelX + panelW - 110) break;
            }
        }
        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        int sx = panelX + 16, sy = panelY + 70;
        for (ModuleCategory category : ModuleCategory.values()) {
            if (inside(mouseX, mouseY, sx, sy, 132, 30)) { selected = category; return true; }
            sy += 38;
        }
        for (Row row : rows) {
            if (inside(mouseX, mouseY, row.x, row.y, row.w, row.h)) {
                row.module.toggle();
                ClientConfig.save();
                return true;
            }
        }
        if (selected == ModuleCategory.VISUALS) {
            int contentX = panelX + 164;
            int settingsY = panelY + panelH - 116;
            if (inside(mouseX, mouseY, contentX, settingsY + 12, 72, 26)) {
                ModuleRegistry.blockEspColor = nextColor(ModuleRegistry.blockEspColor);
                ClientConfig.save(); return true;
            }
            if (inside(mouseX, mouseY, contentX + 78, settingsY + 12, 150, 26)) {
                ModuleRegistry.outlineWidth = ModuleRegistry.outlineWidth >= 4.0f ? 1.0f : ModuleRegistry.outlineWidth + 0.5f;
                ClientConfig.save(); return true;
            }
            if (inside(mouseX, mouseY, contentX + 240, settingsY + 12, 130, 26)) {
                ModuleRegistry.renderDistance = ModuleRegistry.renderDistance >= 96 ? 16 : ModuleRegistry.renderDistance + 16;
                ClientConfig.save(); return true;
            }
            String[] blockNames = {"chest", "barrel", "ender_chest", "shulker_box", "spawner", "diamond_ore", "ancient_debris"};
            int bx = contentX;
            for (String block : blockNames) {
                String label = (ModuleRegistry.selectedBlocks.contains("minecraft:" + block) ? "[x] " : "[ ] ") + block;
                int w = font.width(label) + 14;
                if (inside(mouseX, mouseY, bx, settingsY + 50, w, 18)) {
                    String id = "minecraft:" + block;
                    if (!ModuleRegistry.selectedBlocks.remove(id)) ModuleRegistry.selectedBlocks.add(id);
                    ClientConfig.save(); return true;
                }
                bx += w;
                if (bx > panelX + panelW - 110) break;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        ClientConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
    private static int nextColor(int color) {
        int[] palette = {0xFF38D9FF, 0xFFFF4D9D, 0xFF7CFF6B, 0xFFFFC857, 0xFFB58CFF, 0xFFFFFFFF};
        for (int i = 0; i < palette.length; i++) if (palette[i] == color) return palette[(i + 1) % palette.length];
        return palette[0];
    }
    private static void rounded(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1 + 5, y1, x2 - 5, y2, color);
        g.fill(x1, y1 + 5, x2, y2 - 5, color);
        g.fill(x1 + 2, y1 + 2, x2 - 2, y2 - 2, color);
    }
}
