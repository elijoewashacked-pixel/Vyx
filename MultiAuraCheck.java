package com.apex.client.gui;

import com.apex.client.config.ClientConfig;
import com.apex.client.module.Module;
import com.apex.client.module.ModuleCategory;
import com.apex.client.module.ModuleRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ApexClientScreen extends Screen {
    private static final int BLOCK_COLUMNS = 3;
    private static final int BLOCK_ITEM_HEIGHT = 31;
    private static final int BLOCK_ROW_STEP = 38;

    private ModuleCategory selected = ModuleCategory.MOVEMENT;
    private final List<Row> rows = new ArrayList<>();
    private final List<BlockRow> blockRows = new ArrayList<>();
    private final Map<String, Float> hoverAmounts = new HashMap<>();
    private final Map<String, Float> clickAmounts = new HashMap<>();
    private List<String> blockCatalog = List.of();
    private List<String> filteredBlockCache = List.of();
    private String lastFilteredQuery;
    private String blockSearch = "";
    private boolean blockSearchFocused;
    private int blockPage;
    private int panelX, panelY, panelW, panelH;
    private double pointerX, pointerY;

    private record Row(Module module, int x, int y, int w, int h) {}
    private record BlockRow(String id, int x, int y, int w, int h) {}

    public ApexClientScreen() { super(Component.literal("Apex Client")); }

    /** Prevent Minecraft's default screen background from requesting blur. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // Intentionally empty: this screen draws its own dim background in render().
    }

    /** Extra guard: never allow the vanilla blur pass to run for this screen. */
    @Override
    protected void renderBlurredBackground(GuiGraphics g) {
        // Intentionally empty.
    }

    @Override
    protected void init() {
        panelW = Math.min(760, width - 32);
        panelH = Math.min(470, height - 32);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        // Use the live block registry, so vanilla blocks and blocks added by loaded mods
        // are all selectable without maintaining a manually curated list.
        blockCatalog = BuiltInRegistries.BLOCK.keySet().stream()
                .map(Object::toString)
                .filter(id -> !id.equals("minecraft:air")
                        && !id.equals("minecraft:cave_air")
                        && !id.equals("minecraft:void_air"))
                .sorted()
                .toList();
        lastFilteredQuery = null;
        clampBlockPage();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        pointerX = mouseX;
        pointerY = mouseY;
        // Do not call renderBackground or super.render: both can request Minecraft's global blur.
        rows.clear();
        blockRows.clear();
        g.fill(0, 0, width, height, 0x99040810);
        long now = System.currentTimeMillis();
        float rgbPhase = (now % 7000L) / 7000.0f;
        float rgbPulse = 0.82f + 0.18f * (0.5f + 0.5f * (float) Math.sin(now / 420.0));

        rounded(g, panelX, panelY, panelX + panelW, panelY + panelH, 0xF0111725);
        rounded(g, panelX, panelY, panelX + panelW, panelY + 54, 0xFF151F31);
        rgbGlowFrame(g, panelX, panelY, panelX + panelW, panelY + 54, rgbPhase, 0.78f * rgbPulse);
        g.drawString(font, "APEX", panelX + 22, panelY + 17, 0xFFFFFFFF, false);
        g.drawString(font, "CLIENT  /  0.6.7 ALPHA", panelX + 82, panelY + 19, 0xFF55DDF5, false);
        g.drawString(font, "RIGHT SHIFT  ·  CLOSE", panelX + panelW - 160, panelY + 20, 0xFF8794A8, false);

        int sideX = panelX + 16;
        int sideY = panelY + 70;
        int categoryIndex = 0;
        for (ModuleCategory category : ModuleCategory.values()) {
            boolean activeCategory = category == selected;
            float hover = animateHover("category:" + category.name(),
                    inside(mouseX, mouseY, sideX, sideY, 132, 30));
            int yOffset = (int) Math.round(-hover * 2.0f - animateClick("category:" + category.name()) * 3.0f);
            int drawY = sideY + yOffset;
            int color = activeCategory ? 0xFF253A55 : (hover > 0.05f ? 0xFF1E2D42 : 0xFF172131);
            rounded(g, sideX, drawY, sideX + 132, drawY + 30, color);
            rgbGlowFrame(g, sideX, drawY, sideX + 132, drawY + 30,
                    rgbPhase + categoryIndex * 0.115f, (activeCategory ? 0.95f : 0.38f + hover * 0.28f) * rgbPulse);
            g.drawString(font, category.title, sideX + 12, drawY + 10,
                    activeCategory ? 0xFF65E4FF : 0xFFB4C0D0, false);
            sideY += 38;
            categoryIndex++;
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
            float hover = animateHover("module:" + module.name(), inside(mouseX, mouseY, x, y, colW, 52));
            int yOffset = (int) Math.round(-hover * 2.0f - animateClick("module:" + module.name()) * 3.0f);
            int drawY = y + yOffset;
            int cardColor = module.enabled() ? 0xFF20394A : (hover > 0.05f ? 0xFF202E42 : 0xFF1A2535);
            rounded(g, x, drawY, x + colW, drawY + 52, cardColor);
            rgbGlowFrame(g, x, drawY, x + colW, drawY + 52,
                    rgbPhase + (index * 0.071f), (module.enabled() ? 0.92f : 0.34f + hover * 0.3f) * rgbPulse);
            g.drawString(font, module.name(), x + 12, drawY + 9, 0xFFF3F7FC, false);
            String desc = module.description();
            // Reserve space for the toggle at the right so descriptions never run beneath it.
            int descriptionWidth = Math.max(36, colW - 84);
            if (font.width(desc) > descriptionWidth) {
                desc = font.plainSubstrByWidth(desc, descriptionWidth - 8) + "…";
            }
            g.drawString(font, desc, x + 12, drawY + 27, 0xFF9AA9BC, false);
            rounded(g, x + colW - 42, drawY + 17, x + colW - 14, drawY + 34,
                    module.enabled() ? 0xFF55DDF5 : 0xFF455166);
            rgbGlowFrame(g, x + colW - 42, drawY + 17, x + colW - 14, drawY + 34,
                    rgbPhase + (index * 0.071f) + 0.2f, module.enabled() ? 0.95f : 0.28f);
            g.fill(x + colW - (module.enabled() ? 24 : 40), drawY + 19,
                    x + colW - (module.enabled() ? 16 : 32), drawY + 32, 0xFFFFFFFF);
            rows.add(new Row(module, x, drawY, colW, 52));
            index++;
        }

        if (selected == ModuleCategory.BLOCKS) {
            renderBlockPicker(g, contentX, rgbPhase, rgbPulse);
        } else if (selected == ModuleCategory.CUSTOMIZE) {
            renderCustomize(g, contentX, rgbPhase, rgbPulse);
        } else if (selected == ModuleCategory.COMBAT) {
            renderCombatTuning(g, contentX, rgbPhase, rgbPulse);
        } else if (selected == ModuleCategory.MOVEMENT) {
            renderMovementTuning(g, contentX, rgbPhase, rgbPulse);
        }

        // Draw the main frame last so the animated RGB edge remains visible above the header.
        rgbGlowFrame(g, panelX, panelY, panelX + panelW, panelY + panelH, rgbPhase, 1.0f * rgbPulse);
    }

    private int[] blockControlWidths(int contentW) {
        int available = Math.max(4, contentW - 18);
        int gap = 6;
        int width = (available - gap * 3) / 4;
        int first = width;
        int second = width;
        int third = width;
        int fourth = available - first - second - third - gap * 3;
        return new int[]{first, second, third, Math.max(1, fourth)};
    }

    private void renderBlockPicker(GuiGraphics g, int contentX, float rgbPhase, float rgbPulse) {
        int contentW = panelX + panelW - 18 - contentX;
        int settingsY = panelY + 126;

        int[] widths = blockControlWidths(contentW);
        int gap = 6;
        int colorX = contentX;
        int outlineX = colorX + widths[0] + gap;
        int rangeX = outlineX + widths[1] + gap;
        int linesX = rangeX + widths[2] + gap;
        drawSettingButton(g, colorX, settingsY, widths[0], 24,
                "Color: " + ModuleRegistry.blockEspColorName(), rgbPhase, rgbPulse);
        drawSettingButton(g, outlineX, settingsY, widths[1], 24,
                "Outline: " + String.format(Locale.ROOT, "%.1f", ModuleRegistry.outlineWidth), rgbPhase + 0.12f, rgbPulse);
        drawSettingButton(g, rangeX, settingsY, widths[2], 24,
                "Range: " + ModuleRegistry.blockEspRange + " / 128", rgbPhase + 0.24f, rgbPulse);
        drawSettingButton(g, linesX, settingsY, widths[3], 24,
                "Block Lines: " + (ModuleRegistry.blockEspTracers ? "On" : "Off"), rgbPhase + 0.36f, rgbPulse);

        int searchY = panelY + 154;
        rounded(g, contentX, searchY, contentX + contentW, searchY + 28,
                blockSearchFocused ? 0xFF24384D : 0xFF182536);
        rgbGlowFrame(g, contentX, searchY, contentX + contentW, searchY + 28,
                rgbPhase + 0.31f, blockSearchFocused ? 0.95f * rgbPulse : 0.42f * rgbPulse);
        String searchLabel = blockSearch.isEmpty() ? "Search every registered block..." : blockSearch;
        int searchColor = blockSearch.isEmpty() ? 0xFF8192A8 : 0xFFF0F6FC;
        String clippedSearch = font.width(searchLabel) > contentW - 46
                ? font.plainSubstrByWidth(searchLabel, contentW - 52) + "…" : searchLabel;
        g.drawString(font, clippedSearch, contentX + 10, searchY + 10, searchColor, false);
        g.drawString(font, "×", contentX + contentW - 20, searchY + 9, 0xFFB6C5D6, false);

        List<String> filtered = filteredBlockIds();
        int selectedCount = (int) blockCatalog.stream().filter(ModuleRegistry.selectedBlocks::contains).count();
        String status = filtered.size() + " shown / " + blockCatalog.size() + " blocks    ·    "
                + selectedCount + " selected    ·    " + ModuleRegistry.blockEspRange + " block range";
        g.drawString(font, status, contentX, searchY + 37, 0xFF9AAABD, false);
        g.drawString(font, "Block lines also require Tracers enabled in the Visuals tab · loaded chunks only",
                contentX, searchY + 50, 0xFF71869D, false);

        int listY = panelY + 215;
        int itemGap = 8;
        int itemW = (contentW - itemGap * (BLOCK_COLUMNS - 1)) / BLOCK_COLUMNS;
        int pageSize = blockPageSize();
        int start = blockPage * pageSize;
        int end = Math.min(filtered.size(), start + pageSize);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % BLOCK_COLUMNS;
            int row = local / BLOCK_COLUMNS;
            int x = contentX + col * (itemW + itemGap);
            int y = listY + row * BLOCK_ROW_STEP;
            String id = filtered.get(i);
            boolean active = ModuleRegistry.selectedBlocks.contains(id);
            String key = "block:" + id;
            float hover = animateHover(key, inside(pointerX, pointerY, x, y, itemW, BLOCK_ITEM_HEIGHT));
            float click = animateClick(key);
            int drawY = y + (int) Math.round(-hover * 1.5f - click * 2.5f);
            rounded(g, x, drawY + 2, x + itemW, drawY + BLOCK_ITEM_HEIGHT + 2, 0x50000000);
            rounded(g, x, drawY, x + itemW, drawY + BLOCK_ITEM_HEIGHT,
                    active ? 0xFF1D3B3C : (hover > 0.05f ? 0xFF24364A : 0xFF1A2636));
            rgbGlowFrame(g, x, drawY, x + itemW, drawY + BLOCK_ITEM_HEIGHT,
                    rgbPhase + local * 0.027f, (active ? 0.86f : 0.24f + hover * 0.25f) * rgbPulse);

            String label = (active ? "✓ " : "· ") + displayBlockName(id);
            if (font.width(label) > itemW - 18) label = font.plainSubstrByWidth(label, itemW - 26) + "…";
            g.drawString(font, label, x + 9, drawY + 11, active ? 0xFF72E6C0 : 0xFFCBD5E1, false);
            blockRows.add(new BlockRow(id, x, drawY, itemW, BLOCK_ITEM_HEIGHT));
        }

        if (filtered.isEmpty()) {
            g.drawString(font, "No blocks match that search.", contentX + 8, listY + 18, 0xFFFFA4A4, false);
        }

        int pageCount = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        int footerY = panelY + panelH - 29;
        int buttonW = 64;
        drawPagerButton(g, contentX, footerY, buttonW, "PREV", blockPage > 0,
                rgbPhase + 0.08f, rgbPulse);
        String pageLabel = "PAGE " + (blockPage + 1) + " / " + pageCount;
        int pageLabelX = contentX + (contentW - font.width(pageLabel)) / 2;
        g.drawString(font, pageLabel, pageLabelX, footerY + 8, 0xFFB7C5D6, false);
        drawPagerButton(g, contentX + contentW - buttonW, footerY, buttonW, "NEXT",
                blockPage + 1 < pageCount, rgbPhase + 0.46f, rgbPulse);
        g.drawString(font, "Scroll over the list or use the arrows to change pages",
                contentX, footerY - 15, 0xFF718197, false);
    }

    private static final int[] HUD_PALETTE = {
            0xFF55DDF5, 0xFFB58CFF, 0xFFFF5FA2, 0xFF75E6A5,
            0xFFFFC857, 0xFFFF6B5F, 0xFF6D9EFF, 0xFFFFFFFF
    };
    private static final String[] HUD_PALETTE_NAMES = {
            "CYAN", "VIOLET", "ROSE", "MINT", "AMBER", "CORAL", "BLUE", "WHITE"
    };
    private static final String[] HUD_STYLE_NAMES = {"SLEEK", "MINIMAL", "NEON", "COMPACT"};
    private static final int[][] TRIGGER_DELAY_PRESETS = {
            {1, 1}, {2, 2}, {3, 3}, {1, 3}, {2, 4}, {3, 5}
    };

    private void renderCustomize(GuiGraphics g, int contentX, float rgbPhase, float rgbPulse) {
        int contentW = panelX + panelW - 18 - contentX;
        int previewY = panelY + 94;
        g.drawString(font, "HUD CUSTOMIZATION", contentX, panelY + 74, 0xFFF1F5FA, false);
        g.drawString(font, "Preview updates live while you change the options below.",
                contentX, panelY + 84, 0xFF8D9CB0, false);

        rounded(g, contentX, previewY, contentX + contentW, previewY + 112, 0xD00B1421);
        rgbGlowFrame(g, contentX, previewY, contentX + contentW, previewY + 112, rgbPhase, 0.48f * rgbPulse);
        int accent = ModuleRegistry.hudAccentColor | 0xFF000000;
        g.fill(contentX + 14, previewY + 15, contentX + 17, previewY + 96, accent);
        g.drawString(font, "APEX CLIENT", contentX + 27, previewY + 18, accent, false);
        g.drawString(font, "ACTIVE MODULES", contentX + 126, previewY + 18, 0xFFCCD6E2, false);
        int sampleY = previewY + 43;
        String[] samples = {"Speed", "Entity ESP", "Block ESP"};
        for (int i = 0; i < samples.length; i++) {
            int sx = contentX + 27 + i * 105;
            rounded(g, sx, sampleY, sx + 94, sampleY + 29, 0xB9152130);
            g.fill(sx, sampleY, sx + 3, sampleY + 29, accent);
            g.drawString(font, samples[i], sx + 9, sampleY + 11, 0xFFF0F4F8, false);
        }
        g.drawString(font, "STYLE: " + HUD_STYLE_NAMES[Math.max(0, Math.min(3, ModuleRegistry.hudStyle))]
                        + "     ANIMATIONS: " + (ModuleRegistry.hudAnimations ? "ON" : "OFF"),
                contentX + 27, previewY + 84, 0xFF91A1B5, false);

        int controlsY = panelY + 218;
        int buttonGap = 8;
        int buttonW = (contentW - buttonGap * 2) / 3;
        drawSettingButton(g, contentX, controlsY, buttonW, 30,
                "Style: " + HUD_STYLE_NAMES[Math.max(0, Math.min(3, ModuleRegistry.hudStyle))],
                rgbPhase + 0.04f, rgbPulse);
        drawSettingButton(g, contentX + buttonW + buttonGap, controlsY, buttonW, 30,
                "Animations: " + (ModuleRegistry.hudAnimations ? "ON" : "OFF"),
                rgbPhase + 0.18f, rgbPulse);
        drawSettingButton(g, contentX + (buttonW + buttonGap) * 2, controlsY, buttonW, 30,
                "Fullbright: " + String.format(Locale.ROOT, "%.1f×", ModuleRegistry.fullbrightGamma),
                rgbPhase + 0.32f, rgbPulse);

        g.drawString(font, "ACCENT COLOR", contentX, controlsY + 45, 0xFFDCE5EF, false);
        int paletteY = controlsY + 61;
        int swatchGap = 8;
        int swatchW = (contentW - swatchGap * 3) / 4;
        for (int i = 0; i < HUD_PALETTE.length; i++) {
            int col = i % 4;
            int row = i / 4;
            int x = contentX + col * (swatchW + swatchGap);
            int y = paletteY + row * 34;
            boolean active = (ModuleRegistry.hudAccentColor & 0xFFFFFF) == (HUD_PALETTE[i] & 0xFFFFFF);
            String key = "palette:" + i;
            float hover = animateHover(key, inside(pointerX, pointerY, x, y, swatchW, 28));
            float click = animateClick(key);
            int drawY = y + (int) Math.round(-hover * 1.5f - click * 2.5f);
            rounded(g, x, drawY + 2, x + swatchW, drawY + 30, 0x50000000);
            rounded(g, x, drawY, x + swatchW, drawY + 28,
                    active ? 0xFF293D52 : (hover > 0.05f ? 0xFF24364A : 0xFF182536));
            g.fill(x + 6, drawY + 6, x + 22, drawY + 22, HUD_PALETTE[i]);
            if (active) rgbGlowFrame(g, x, drawY, x + swatchW, drawY + 28, rgbPhase + i * 0.08f, 0.95f * rgbPulse);
            g.drawString(font, HUD_PALETTE_NAMES[i], x + 29, drawY + 10, 0xFFE2EAF3, false);
        }

        int aimY = panelY + panelH - 55;
        drawSettingButton(g, contentX, aimY, contentW, 26,
                "Aim Assist camera step: " + String.format(Locale.ROOT, "%.3f", ModuleRegistry.aimAssistStrength)
                        + "  ·  click to adjust smoothing", rgbPhase + 0.5f, rgbPulse);
        g.drawString(font, "Fullbright uses extended client gamma (shader packs may override it).",
                contentX, aimY - 14, 0xFF77889D, false);
    }

    private void renderCombatTuning(GuiGraphics g, int contentX, float rgbPhase, float rgbPulse) {
        int contentW = panelX + panelW - 18 - contentX;
        int settingsY = panelY + 270;
        String delayLabel = ModuleRegistry.triggerDelayMin == ModuleRegistry.triggerDelayMax
                ? "TriggerBot test interval: " + ModuleRegistry.triggerDelayMin + " tick(s)"
                : "TriggerBot test interval: " + ModuleRegistry.triggerDelayMin + "–"
                    + ModuleRegistry.triggerDelayMax + " ticks";
        drawSettingButton(g, contentX, settingsY, contentW, 26,
                delayLabel + "  ·  click to cycle", rgbPhase + 0.42f, rgbPulse);
        g.drawString(font, "Deterministic midpoint delay · line-of-sight required · normal attack cooldown",
                contentX, settingsY + 34, 0xFF77889D, false);
    }

    private String settingKey(int x, int y) { return "setting:" + x + ":" + y; }

    private void drawSettingButton(GuiGraphics g, int x, int y, int w, int h,
                                   String label, float rgbPhase, float rgbPulse) {
        String key = settingKey(x, y);
        float hover = animateHover(key, inside(pointerX, pointerY, x, y, w, h));
        float click = animateClick(key);
        int drawY = y + (int) Math.round(-hover * 2.0f - click * 3.0f);
        rounded(g, x, drawY + 2, x + w, drawY + h + 2, 0x55000000);
        rounded(g, x, drawY, x + w, drawY + h,
                hover > 0.05f ? 0xFF243A50 : 0xFF1A2A3D);
        rgbGlowFrame(g, x, drawY, x + w, drawY + h,
                rgbPhase, (0.48f + hover * 0.24f) * rgbPulse);
        String clipped = font.width(label) > w - 12 ? font.plainSubstrByWidth(label, w - 16) + "…" : label;
        g.drawString(font, clipped, x + 7, drawY + Math.max(5, (h - 9) / 2), 0xFFE1EAF4, false);
    }

    private void drawPagerButton(GuiGraphics g, int x, int y, int w, String label,
                                 boolean enabled, float rgbPhase, float rgbPulse) {
        String key = "pager:" + x + ":" + y;
        float hover = animateHover(key, enabled && inside(pointerX, pointerY, x, y, w, 20));
        float click = animateClick(key);
        int drawY = y + (int) Math.round(-hover * 1.5f - click * 2.5f);
        rounded(g, x, drawY + 2, x + w, drawY + 22, 0x50000000);
        rounded(g, x, drawY, x + w, drawY + 20,
                enabled ? (hover > 0.05f ? 0xFF2A425A : 0xFF24384D) : 0xFF182231);
        rgbGlowFrame(g, x, drawY, x + w, drawY + 20, rgbPhase,
                enabled ? (0.58f + hover * 0.22f) * rgbPulse : 0.16f);
        int textColor = enabled ? 0xFFE2EDF8 : 0xFF657387;
        g.drawString(font, label, x + (w - font.width(label)) / 2, drawY + 6, textColor, false);
    }

    private List<String> filteredBlockIds() {
        String query = blockSearch.toLowerCase(Locale.ROOT).trim();
        if (query.equals(lastFilteredQuery)) return filteredBlockCache;
        lastFilteredQuery = query;
        if (query.isEmpty()) {
            filteredBlockCache = blockCatalog;
        } else {
            filteredBlockCache = blockCatalog.stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).contains(query)
                            || displayBlockName(id).toLowerCase(Locale.ROOT).contains(query))
                    .toList();
        }
        return filteredBlockCache;
    }

    private static String displayBlockName(String id) {
        int separator = id.indexOf(':');
        if (separator < 0) return id.replace('_', ' ');
        String namespace = id.substring(0, separator);
        String path = id.substring(separator + 1).replace('_', ' ');
        return namespace.equals("minecraft") ? path : namespace + " / " + path;
    }

    private void renderMovementTuning(GuiGraphics g, int contentX, float rgbPhase, float rgbPulse) {
        int contentW = panelX + panelW - 18 - contentX;
        int settingsY = panelY + panelH - 43;
        drawSettingButton(g, contentX, settingsY, contentW, 26,
                "Freecam speed: " + String.format(Locale.ROOT, "%.2f", ModuleRegistry.freecamSpeed)
                        + "  ·  click to cycle  ·  F6 toggles Freecam",
                rgbPhase + 0.36f, rgbPulse);
    }

    private int blockRowsPerPage() {
        if (panelH >= 440) return 5;
        if (panelH >= 410) return 4;
        return 3;
    }

    private int blockPageSize() { return BLOCK_COLUMNS * blockRowsPerPage(); }

    private void clampBlockPage() {
        int total = filteredBlockIds().size();
        int maxPage = Math.max(0, (total - 1) / blockPageSize());
        blockPage = Math.max(0, Math.min(blockPage, maxPage));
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
            if (inside(mouseX, mouseY, sx, sy - 4, 132, 38)) {
                selected = category;
                blockSearchFocused = false;
                triggerClick("category:" + category.name());
                return true;
            }
            sy += 38;
        }
        if (selected == ModuleCategory.BLOCKS) {
            int searchX = panelX + 164;
            int searchY = panelY + 154;
            int searchW = panelX + panelW - 18 - searchX;
            if (!inside(mouseX, mouseY, searchX, searchY, searchW, 28)) blockSearchFocused = false;
        }

        for (Row row : rows) {
            if (inside(mouseX, mouseY, row.x, row.y, row.w, row.h)) {
                row.module.toggle();
                triggerClick("module:" + row.module.name());
                ClientConfig.save();
                return true;
            }
        }

        if (selected == ModuleCategory.BLOCKS) {
            int contentX = panelX + 164;
            int contentW = panelX + panelW - 18 - contentX;
            int settingsY = panelY + 126;
            int searchY = panelY + 154;
            int footerY = panelY + panelH - 29;

            if (inside(mouseX, mouseY, contentX, searchY, contentW, 28)) {
                blockSearchFocused = true;
                if (mouseX >= contentX + contentW - 26) {
                    blockSearch = "";
                    blockPage = 0;
                }
                return true;
            }
            blockSearchFocused = false;

            int[] widths = blockControlWidths(contentW);
            int gap = 6;
            int colorX = contentX;
            int outlineX = colorX + widths[0] + gap;
            int rangeX = outlineX + widths[1] + gap;
            int linesX = rangeX + widths[2] + gap;
            if (inside(mouseX, mouseY, colorX, settingsY - 5, widths[0], 32)) {
                triggerClick(settingKey(colorX, settingsY));
                ModuleRegistry.blockEspColorMode = (ModuleRegistry.blockEspColorMode + 1)
                        % ModuleRegistry.BLOCK_ESP_COLOR_NAMES.length;
                ClientConfig.save();
                return true;
            }
            if (inside(mouseX, mouseY, outlineX, settingsY - 5, widths[1], 32)) {
                triggerClick(settingKey(outlineX, settingsY));
                ModuleRegistry.outlineWidth = ModuleRegistry.outlineWidth >= 4.0f
                        ? 1.0f : ModuleRegistry.outlineWidth + 0.5f;
                ClientConfig.save();
                return true;
            }
            if (inside(mouseX, mouseY, rangeX, settingsY - 5, widths[2], 32)) {
                triggerClick(settingKey(rangeX, settingsY));
                int[] ranges = {16, 32, 48, 64, 80, 96, 112, 128};
                int current = 0;
                for (int i = 0; i < ranges.length; i++) {
                    if (ranges[i] == ModuleRegistry.blockEspRange) current = i;
                }
                ModuleRegistry.blockEspRange = ranges[(current + 1) % ranges.length];
                ClientConfig.save();
                return true;
            }
            if (inside(mouseX, mouseY, linesX, settingsY - 5, widths[3], 32)) {
                triggerClick(settingKey(linesX, settingsY));
                ModuleRegistry.blockEspTracers = !ModuleRegistry.blockEspTracers;
                ClientConfig.save();
                return true;
            }
            for (BlockRow row : blockRows) {
                if (inside(mouseX, mouseY, row.x, row.y, row.w, row.h)) {
                    if (!ModuleRegistry.selectedBlocks.remove(row.id)) ModuleRegistry.selectedBlocks.add(row.id);
                    triggerClick("block:" + row.id);
                    ClientConfig.save();
                    return true;
                }
            }

            if (inside(mouseX, mouseY, contentX, footerY - 4, 64, 28)) {
                triggerClick("pager:" + contentX + ":" + footerY);
                blockPage = Math.max(0, blockPage - 1);
                return true;
            }
            if (inside(mouseX, mouseY, contentX + contentW - 64, footerY - 4, 64, 28)) {
                triggerClick("pager:" + (contentX + contentW - 64) + ":" + footerY);
                int pageCount = Math.max(1, (filteredBlockIds().size() + blockPageSize() - 1) / blockPageSize());
                blockPage = Math.min(pageCount - 1, blockPage + 1);
                return true;
            }
        } else if (selected == ModuleCategory.MOVEMENT) {
            blockSearchFocused = false;
            int contentX = panelX + 164;
            int contentW = panelX + panelW - 18 - contentX;
            int settingsY = panelY + panelH - 43;
            if (inside(mouseX, mouseY, contentX, settingsY - 5, contentW, 34)) {
                triggerClick(settingKey(contentX, settingsY));
                float[] speeds = {0.25f, 0.45f, 0.65f, 0.90f, 1.25f, 1.75f, 2.50f};
                int current = 0;
                for (int i = 0; i < speeds.length; i++) {
                    if (Math.abs(speeds[i] - ModuleRegistry.freecamSpeed) < 0.01f) current = i;
                }
                ModuleRegistry.freecamSpeed = speeds[(current + 1) % speeds.length];
                ClientConfig.save();
                return true;
            }
        } else if (selected == ModuleCategory.COMBAT) {
            blockSearchFocused = false;
            int contentX = panelX + 164;
            int contentW = panelX + panelW - 18 - contentX;
            int settingsY = panelY + 270;
            if (inside(mouseX, mouseY, contentX, settingsY - 5, contentW, 34)) {
                triggerClick(settingKey(contentX, settingsY));
                int current = 0;
                for (int i = 0; i < TRIGGER_DELAY_PRESETS.length; i++) {
                    if (TRIGGER_DELAY_PRESETS[i][0] == ModuleRegistry.triggerDelayMin
                            && TRIGGER_DELAY_PRESETS[i][1] == ModuleRegistry.triggerDelayMax) {
                        current = i;
                        break;
                    }
                }
                int next = (current + 1) % TRIGGER_DELAY_PRESETS.length;
                ModuleRegistry.triggerDelayMin = TRIGGER_DELAY_PRESETS[next][0];
                ModuleRegistry.triggerDelayMax = TRIGGER_DELAY_PRESETS[next][1];
                ClientConfig.save();
                return true;
            }
        } else if (selected == ModuleCategory.CUSTOMIZE) {
            blockSearchFocused = false;
            int contentX = panelX + 164;
            int contentW = panelX + panelW - 18 - contentX;
            int controlsY = panelY + 218;
            int buttonGap = 8;
            int buttonW = (contentW - buttonGap * 2) / 3;

            if (inside(mouseX, mouseY, contentX, controlsY - 5, buttonW, 38)) {
                triggerClick(settingKey(contentX, controlsY));
                ModuleRegistry.hudStyle = (ModuleRegistry.hudStyle + 1) % HUD_STYLE_NAMES.length;
                ClientConfig.save();
                return true;
            }
            if (inside(mouseX, mouseY, contentX + buttonW + buttonGap, controlsY - 5, buttonW, 38)) {
                triggerClick(settingKey(contentX + buttonW + buttonGap, controlsY));
                ModuleRegistry.hudAnimations = !ModuleRegistry.hudAnimations;
                ClientConfig.save();
                return true;
            }
            if (inside(mouseX, mouseY, contentX + (buttonW + buttonGap) * 2, controlsY - 5, buttonW, 38)) {
                triggerClick(settingKey(contentX + (buttonW + buttonGap) * 2, controlsY));
                double[] levels = {8.0, 10.0, 12.5, 15.0};
                int current = 0;
                for (int i = 0; i < levels.length; i++) if (Math.abs(levels[i] - ModuleRegistry.fullbrightGamma) < 0.01) current = i;
                ModuleRegistry.fullbrightGamma = levels[(current + 1) % levels.length];
                ClientConfig.save();
                return true;
            }

            int paletteY = controlsY + 61;
            int swatchGap = 8;
            int swatchW = (contentW - swatchGap * 3) / 4;
            for (int i = 0; i < HUD_PALETTE.length; i++) {
                int col = i % 4;
                int row = i / 4;
                int x = contentX + col * (swatchW + swatchGap);
                int y = paletteY + row * 34;
                if (inside(mouseX, mouseY, x, y - 4, swatchW, 36)) {
                    triggerClick("palette:" + i);
                    ModuleRegistry.hudAccentColor = HUD_PALETTE[i];
                    ClientConfig.save();
                    return true;
                }
            }

            int aimY = panelY + panelH - 55;
            if (inside(mouseX, mouseY, contentX, aimY - 5, contentW, 34)) {
                triggerClick(settingKey(contentX, aimY));
                float[] strengths = {0.045f, 0.060f, 0.075f, 0.090f};
                int current = 0;
                for (int i = 0; i < strengths.length; i++) if (Math.abs(strengths[i] - ModuleRegistry.aimAssistStrength) < 0.002f) current = i;
                ModuleRegistry.aimAssistStrength = strengths[(current + 1) % strengths.length];
                ClientConfig.save();
                return true;
            }
        } else {
            blockSearchFocused = false;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (selected == ModuleCategory.BLOCKS && verticalAmount != 0.0) {
            int contentX = panelX + 164;
            int contentRight = panelX + panelW - 18;
            int listTop = panelY + 215;
            int listBottom = panelY + panelH - 48;
            if (mouseX >= contentX && mouseX <= contentRight && mouseY >= listTop && mouseY <= listBottom) {
                int pageCount = Math.max(1, (filteredBlockIds().size() + blockPageSize() - 1) / blockPageSize());
                blockPage = Math.max(0, Math.min(pageCount - 1,
                        blockPage + (verticalAmount > 0 ? -1 : 1)));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (selected == ModuleCategory.BLOCKS && blockSearchFocused) {
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!blockSearch.isEmpty()) {
                    int end = blockSearch.offsetByCodePoints(blockSearch.length(), -1);
                    blockSearch = blockSearch.substring(0, end);
                    blockPage = 0;
                }
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER
                    || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blockSearchFocused = false;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (selected == ModuleCategory.BLOCKS && blockSearchFocused) {
            int codePoint = event.codepoint();
            if (Character.isValidCodePoint(codePoint) && !Character.isISOControl(codePoint)
                    && blockSearch.length() < 80) {
                blockSearch += new String(Character.toChars(codePoint));
                blockPage = 0;
                return true;
            }
        }
        return super.charTyped(event);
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

    private float animateHover(String key, boolean hovered) {
        float current = hoverAmounts.getOrDefault(key, 0.0f);
        float target = hovered ? 1.0f : 0.0f;
        float next = current + (target - current) * 0.28f;
        if (Math.abs(target - next) < 0.01f) next = target;
        hoverAmounts.put(key, next);
        return next;
    }

    private void triggerClick(String key) {
        clickAmounts.put(key, 0.0f);
    }

    /** A short damped spring gives click feedback a little bounce without shifting hitboxes. */
    private float animateClick(String key) {
        Float storedAge = clickAmounts.get(key);
        if (storedAge == null) return 0.0f;
        float age = storedAge;
        float bounce = (float) (Math.cos(age * Math.PI * 4.0) * Math.exp(-age * 4.0));
        age += 0.085f;
        if (age >= 1.0f) clickAmounts.remove(key);
        else clickAmounts.put(key, age);
        return bounce;
    }

    /** Draws a softly glowing, continuously animated rainbow frame around a GUI element. */
    private static void rgbGlowFrame(GuiGraphics g, int x1, int y1, int x2, int y2,
                                     float phase, float strength) {
        if (x2 <= x1 || y2 <= y1 || strength <= 0.0f) return;
        float level = Math.max(0.0f, Math.min(1.0f, strength));
        drawRgbBorder(g, x1 - 4, y1 - 4, x2 + 4, y2 + 4, 4, phase, Math.round(24 * level));
        drawRgbBorder(g, x1 - 2, y1 - 2, x2 + 2, y2 + 2, 2, phase + 0.025f, Math.round(58 * level));
        drawRgbBorder(g, x1, y1, x2, y2, 1, phase, Math.round(230 * level));
    }

    private static void drawRgbBorder(GuiGraphics g, int x1, int y1, int x2, int y2,
                                      int thickness, float phase, int alpha) {
        if (alpha <= 0 || x2 <= x1 || y2 <= y1) return;
        int w = x2 - x1;
        int h = y2 - y1;
        float perimeter = 2.0f * (w + h);
        drawRgbHorizontal(g, x1, x2, y1, thickness, phase, 0.0f, 1.0f, perimeter, alpha);
        drawRgbVertical(g, x2 - thickness, y1, y2, thickness, phase, w, 1.0f, perimeter, alpha);
        drawRgbHorizontal(g, x1, x2, y2 - thickness, thickness, phase, 2.0f * w + h, -1.0f, perimeter, alpha);
        drawRgbVertical(g, x1, y1, y2, thickness, phase, perimeter, -1.0f, perimeter, alpha);
    }

    private static void drawRgbHorizontal(GuiGraphics g, int x1, int x2, int y, int thickness,
                                          float phase, float edgeOffset, float direction,
                                          float perimeter, int alpha) {
        final int segmentLength = 18;
        int length = x2 - x1;
        for (int offset = 0; offset < length; offset += segmentLength) {
            int segment = Math.min(segmentLength, length - offset);
            float distance = edgeOffset + direction * (offset + segment * 0.5f);
            int color = rainbowColor(phase + distance / perimeter, alpha);
            g.fill(x1 + offset, y, x1 + offset + segment, y + thickness, color);
        }
    }

    private static void drawRgbVertical(GuiGraphics g, int x, int y1, int y2, int thickness,
                                        float phase, float edgeOffset, float direction,
                                        float perimeter, int alpha) {
        final int segmentLength = 18;
        int length = y2 - y1;
        for (int offset = 0; offset < length; offset += segmentLength) {
            int segment = Math.min(segmentLength, length - offset);
            float distance = edgeOffset + direction * (offset + segment * 0.5f);
            int color = rainbowColor(phase + distance / perimeter, alpha);
            g.fill(x, y1 + offset, x + thickness, y1 + offset + segment, color);
        }
    }

    private static int rainbowColor(float hue, int alpha) {
        float normalized = hue - (float) Math.floor(hue);
        float scaled = normalized * 6.0f;
        int sector = (int) scaled;
        float fraction = scaled - sector;
        int rising = Math.round(fraction * 255.0f);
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
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (red << 16) | (green << 8) | blue;
    }

    private static void rounded(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int width = x2 - x1;
        int height = y2 - y1;
        if (width <= 0 || height <= 0) return;
        int radius = Math.min(14, Math.min(width / 2, height / 2));
        if (radius <= 1) {
            g.fill(x1, y1, x2, y2, color);
            return;
        }
        g.fill(x1, y1 + radius, x2, y2 - radius, color);
        for (int row = 0; row < radius; row++) {
            double dy = radius - row - 0.5;
            int inset = radius - (int) Math.floor(Math.sqrt(radius * radius - dy * dy));
            g.fill(x1 + inset, y1 + row, x2 - inset, y1 + row + 1, color);
            g.fill(x1 + inset, y2 - row - 1, x2 - inset, y2 - row, color);
        }
    }
}
