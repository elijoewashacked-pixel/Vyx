package com.apex.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Polished, tabbed APEX Client module interface. */
public final class ApexClientScreen extends Screen {
    private static final int PANEL_WIDTH = 640;
    private static final int PANEL_HEIGHT = 450;
    private static final int CORNER_RADIUS = 13;

    private final Map<String, Float> hoverAmounts = new HashMap<>();
    private final Map<String, Long> clickUntil = new HashMap<>();
    private final List<HitTarget> hitTargets = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private Page selectedPage = Page.MOVEMENT;

    public ApexClientScreen() {
        super(Component.literal("Apex Client"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, Math.max(370, this.width - 16));
        panelHeight = Math.min(PANEL_HEIGHT, Math.max(330, this.height - 16));
        panelX = (this.width - panelWidth) / 2;
        panelY = (this.height - panelHeight) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        Minecraft client = Minecraft.getInstance();
        boolean connected = ApexClient.canToggle(client);
        hitTargets.clear();

        graphics.fill(0, 0, this.width, this.height, 0xD9080D17);
        drawBackdropAccents(graphics, now);
        drawPanel(graphics, now);
        drawHeader(graphics, mouseX, mouseY, now, connected);
        drawSidebar(graphics, mouseX, mouseY, now);
        drawContent(graphics, mouseX, mouseY, now, connected);
        drawFooter(graphics, connected, now);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawBackdropAccents(GuiGraphics graphics, long now) {
        int accent = accentColor(now, 0.0f);
        int soft = withAlpha(accent, 30);
        graphics.fill(0, 0, this.width, 2, withAlpha(accent, 110));
        graphics.fill(0, this.height - 2, this.width, this.height, soft);
        graphics.fill(0, 0, 2, this.height, soft);
        graphics.fill(this.width - 2, 0, this.width, this.height, soft);
    }

    private void drawPanel(GuiGraphics graphics, long now) {
        int accent = accentColor(now, 0.0f);
        roundedRect(graphics, panelX - 1, panelY - 1, panelWidth + 2, panelHeight + 2,
                CORNER_RADIUS + 1, withAlpha(accent, 105));
        roundedRect(graphics, panelX, panelY, panelWidth, panelHeight, CORNER_RADIUS, 0xFF111A29);
        roundedRect(graphics, panelX + 1, panelY + 1, panelWidth - 2, panelHeight - 2,
                CORNER_RADIUS - 1, 0xF90B111C);

        int lineY = panelY + 69;
        for (int i = 0; i < 32; i++) {
            float hue = (hue(now) + i / 32.0f * 0.24f) % 1.0f;
            int color = withAlpha(hsv(hue, 0.78f, 1.0f), 170);
            int x1 = panelX + 18 + (panelWidth - 36) * i / 32;
            int x2 = panelX + 18 + (panelWidth - 36) * (i + 1) / 32;
            graphics.fill(x1, lineY, Math.max(x1 + 1, x2), lineY + 2, color);
        }
    }

    private void drawHeader(GuiGraphics graphics, int mouseX, int mouseY, long now, boolean connected) {
        int accent = accentColor(now, 0.0f);
        int left = panelX + 22;
        graphics.drawString(this.font, Component.literal("APEX"), left, panelY + 20, 0xFFFFFFFF);
        int titleWidth = this.font.width("APEX");
        graphics.drawString(this.font, Component.literal("CLIENT"), left + titleWidth + 8,
                panelY + 20, accent);
        graphics.drawString(this.font, Component.literal("MODULAR GAMEPLAY CLIENT"),
                left, panelY + 41, 0xFF8191A8);

        String badgeText = connected ? "SERVER CONNECTED" : "DISCONNECTED";
        int badgeWidth = this.font.width(badgeText) + 20;
        int badgeX = panelX + panelWidth - badgeWidth - 65;
        roundedRect(graphics, badgeX, panelY + 20, badgeWidth, 23, 8,
                connected ? withAlpha(accent, 48) : 0x66394A60);
        graphics.drawCenteredString(this.font, Component.literal(badgeText), badgeX + badgeWidth / 2,
                panelY + 28, connected ? accent : 0xFF9AA8BA);

        int closeX = panelX + panelWidth - 42;
        int closeY = panelY + 22;
        boolean closeHover = inside(mouseX, mouseY, closeX, closeY, 23, 19);
        roundedRect(graphics, closeX, closeY, 23, 19, 6,
                closeHover ? 0xFF3B2734 : 0xFF1B2636);
        graphics.drawCenteredString(this.font, Component.literal("×"), closeX + 11, closeY + 5,
                closeHover ? 0xFFFF8FA8 : 0xFF8493A8);
        hitTargets.add(new HitTarget("close", closeX, closeY, 23, 19, true, this::onClose));
    }

    private void drawSidebar(GuiGraphics graphics, int mouseX, int mouseY, long now) {
        int x = panelX + 17;
        int y = panelY + 91;
        int width = 122;
        int height = 37;
        int gap = 9;
        roundedRect(graphics, x - 4, y - 8, width + 8, panelHeight - 112, 10, 0x55202D40);
        graphics.drawString(this.font, Component.literal("CATEGORIES"), x + 5, y - 1, 0xFF71839B);
        y += 23;

        for (Page page : Page.values()) {
            boolean active = selectedPage == page;
            boolean hovered = inside(mouseX, mouseY, x, y, width, height);
            float hover = animateHover("tab-" + page.name(), hovered);
            int accent = accentColor(now, hover * 0.16f);
            int fill = active ? 0xFF26364C : mix(0xFF172335, 0xFF2A3B52, hover * 0.7f);
            roundedRect(graphics, x, y, width, height, 8, fill);
            if (active) roundedRect(graphics, x + 1, y + 5, 3, height - 10, 2, accent);
            graphics.drawString(this.font, Component.literal(page.label), x + 12, y + 7,
                    active ? 0xFFFFFFFF : 0xFFB3C0D1);
            graphics.drawString(this.font, Component.literal(page.subtitle), x + 12, y + 21,
                    0xFF8191A8);
            hitTargets.add(new HitTarget("tab-" + page.name(), x, y, width, height, true,
                    () -> selectedPage = page));
            y += height + gap;
        }

        int hintY = panelY + panelHeight - 59;
        graphics.drawString(this.font, Component.literal("RIGHT SHIFT"), x + 6, hintY, 0xFF6E819B);
        graphics.drawString(this.font, Component.literal("TOGGLE MENU"), x + 6, hintY + 12, 0xFF52637A);
    }

    private void drawContent(GuiGraphics graphics, int mouseX, int mouseY, long now, boolean connected) {
        int contentX = panelX + 158;
        int contentWidth = panelWidth - 180;
        int titleY = panelY + 94;
        List<ModuleCard> modules = modulesFor(selectedPage);
        int active = 0;
        for (ModuleCard module : modules) if (module.enabled().getAsBoolean()) active++;

        graphics.drawString(this.font, Component.literal(selectedPage.label.toUpperCase()),
                contentX, titleY, 0xFFF0F4FA);
        graphics.drawString(this.font, Component.literal(selectedPage.description),
                contentX, titleY + 17, 0xFF8393A9);
        String activeText = active + " / " + modules.size() + " ACTIVE";
        graphics.drawString(this.font, Component.literal(activeText),
                contentX + contentWidth - this.font.width(activeText), titleY + 1, 0xFF70839B);

        int top = panelY + 143;
        int gap = 10;
        int cardWidth = (contentWidth - gap) / 2;
        int cardHeight = 61;
        int rowGap = 10;
        for (int i = 0; i < modules.size(); i++) {
            ModuleCard module = modules.get(i);
            int column = i % 2;
            int row = i / 2;
            int x = contentX + column * (cardWidth + gap);
            int y = top + row * (cardHeight + rowGap);
            drawModule(graphics, mouseX, mouseY, now, connected, module,
                    x, y, cardWidth, cardHeight);
        }

        if (!connected) {
            int noticeY = panelY + panelHeight - 74;
            roundedRect(graphics, contentX, noticeY, contentWidth, 25, 7, 0x663A2D22);
            graphics.drawCenteredString(this.font, Component.literal("CONNECT TO A SERVER TO TOGGLE MODULES"),
                    contentX + contentWidth / 2, noticeY + 9, 0xFFFFC36B);
        }
    }

    private List<ModuleCard> modulesFor(Page page) {
        return switch (page) {
            case MOVEMENT -> List.of(
                    new ModuleCard("fly", "Fly", "Vertical movement control", ApexClient::isFlyEnabled, ApexClient::toggleFly),
                    new ModuleCard("speed", "Speed", "Increased movement acceleration", ApexClient::isSpeedEnabled, ApexClient::toggleSpeed),
                    new ModuleCard("high-jump", "High Jump", "Increased jump impulse", ApexClient::isHighJumpEnabled, ApexClient::toggleHighJump),
                    new ModuleCard("spider", "Spider", "Wall-contact climbing impulse", ApexClient::isSpiderEnabled, ApexClient::toggleSpider),
                    new ModuleCard("nofall", "NoFall", "Client-side fall-distance reset", ApexClient::isNoFallEnabled, ApexClient::toggleNoFall),
                    new ModuleCard("boat-fly", "BoatFly", "Vertical boat movement controls", ApexClient::isBoatFlyEnabled, ApexClient::toggleBoatFly)
            );
            case COMBAT -> List.of(
                    new ModuleCard("reach", "Reach", "Client entity-interaction range", ApexClient::isReachEnabled, ApexClient::toggleReach),
                    new ModuleCard("triggerbot", "TriggerBot", "Attacks crosshair targets automatically", ApexClient::isTriggerBotEnabled, ApexClient::toggleTriggerBot)
            );
            case VISUAL -> List.of(
                    new ModuleCard("esp", "ESP", "Entity glow outlines", ApexClient::isEspEnabled, ApexClient::toggleEsp)
            );
            case PLAYER -> List.of(
                    new ModuleCard("auto-sprint", "AutoSprint", "Automatically sprint while moving", ApexClient::isAutoSprintEnabled, ApexClient::toggleAutoSprint)
            );
        };
    }

    private void drawModule(GuiGraphics graphics, int mouseX, int mouseY, long now, boolean connected,
                            ModuleCard module, int x, int y, int width, int height) {
        boolean active = module.enabled().getAsBoolean();
        boolean hovered = inside(mouseX, mouseY, x, y, width, height);
        float hover = animateHover(module.id(), hovered);
        float press = pressAmount(module.id(), now);
        int accent = accentColor(now, hover * 0.16f);
        int drawY = y + (press > 0.0f ? 1 : 0);

        if (hover > 0.02f || active) {
            roundedRect(graphics, x - 1, drawY - 1, width + 2, height + 2, 10,
                    withAlpha(accent, Math.round(22 + hover * 70 + (active ? 28 : 0))));
        }
        int base = connected ? 0xFF192638 : 0xFF151D29;
        int highlight = connected ? 0xFF2A3A50 : 0xFF1D2735;
        int fill = mix(base, highlight, Math.min(1.0f, hover * 0.8f + press * 0.15f));
        roundedRect(graphics, x, drawY, width, height, 9, active ? mix(fill, accent, 0.14f) : fill);
        roundedRect(graphics, x + 1, drawY + 1, width - 2, 2, 1,
                active ? accent : withAlpha(0xFF8FA3BE, Math.round(40 + hover * 85)));

        graphics.drawString(this.font, Component.literal(module.label()), x + 11, drawY + 10,
                connected ? 0xFFF1F5FA : 0xFF78869A);
        graphics.drawString(this.font, Component.literal(trimToWidth(module.description(), width - 67)),
                x + 11, drawY + 31, 0xFF8999AF);

        int pillWidth = 38;
        int pillHeight = 18;
        int pillX = x + width - pillWidth - 9;
        int pillY = drawY + (height - pillHeight) / 2;
        roundedRect(graphics, pillX, pillY, pillWidth, pillHeight, 8,
                active ? withAlpha(accent, 205) : 0xFF273448);
        int dotX = active ? pillX + pillWidth - 13 : pillX + 4;
        roundedRect(graphics, dotX, pillY + 4, 10, 10, 5, 0xFFF6F8FC);

        hitTargets.add(new HitTarget(module.id(), x, y, width, height, connected,
                () -> module.toggle().run()));
    }

    private void drawFooter(GuiGraphics graphics, boolean connected, long now) {
        int y = panelY + panelHeight - 31;
        int x = panelX + 22;
        int statusColor = connected ? 0xFF54D6A0 : 0xFFFFC36B;
        roundedRect(graphics, x, y + 2, 7, 7, 4, statusColor);
        String status = connected ? "READY" : "DISCONNECTED";
        graphics.drawString(this.font, Component.literal(status), x + 13, y, 0xFF9AA9BC);
        String active = "" + ApexClient.activeModuleCount() + " ACTIVE";
        graphics.drawString(this.font, Component.literal(active),
                panelX + panelWidth - 22 - this.font.width(active), y, accentColor(now, 0.0f));
    }

    private float animateHover(String id, boolean hovered) {
        float current = hoverAmounts.getOrDefault(id, 0.0f);
        float target = hovered ? 1.0f : 0.0f;
        float next = current + (target - current) * 0.24f;
        if (Math.abs(next - target) < 0.01f) next = target;
        hoverAmounts.put(id, next);
        return next;
    }

    private float pressAmount(String id, long now) {
        long remaining = clickUntil.getOrDefault(id, 0L) - now;
        return Math.max(0.0f, Math.min(1.0f, remaining / 170.0f));
    }

    private static void roundedRect(GuiGraphics graphics, int x, int y, int width, int height,
                                    int radius, int color) {
        if (width <= 0 || height <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            graphics.fill(x, y, x + width, y + height, color);
            return;
        }
        graphics.fill(x + r, y, x + width - r, y + height, color);
        graphics.fill(x, y + r, x + width, y + height - r, color);
        for (int row = 0; row < r; row++) {
            int dy = r - row;
            int inset = r - (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            graphics.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
            graphics.fill(x + inset, y + height - row - 1,
                    x + width - inset, y + height - row, color);
        }
    }

    private static int accentColor(long now, float hueOffset) {
        return hsv((hue(now) + hueOffset) % 1.0f, 0.72f, 1.0f);
    }

    private static float hue(long now) {
        return (now % 18000L) / 18000.0f;
    }

    private static int hsv(float hue, float saturation, float value) {
        float h = (hue - (float) Math.floor(hue)) * 6.0f;
        int sector = (int) h;
        float fraction = h - sector;
        float p = value * (1.0f - saturation);
        float q = value * (1.0f - saturation * fraction);
        float t = value * (1.0f - saturation * (1.0f - fraction));
        float r, g, b;
        switch (sector) {
            case 0 -> { r = value; g = t; b = p; }
            case 1 -> { r = q; g = value; b = p; }
            case 2 -> { r = p; g = value; b = t; }
            case 3 -> { r = p; g = q; b = value; }
            case 4 -> { r = t; g = p; b = value; }
            default -> { r = value; g = p; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0x00FFFFFF);
    }

    private static int mix(int first, int second, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int a = (int) (((first >>> 24) & 255) * (1 - t) + ((second >>> 24) & 255) * t);
        int r = (int) (((first >>> 16) & 255) * (1 - t) + ((second >>> 16) & 255) * t);
        int g = (int) (((first >>> 8) & 255) * (1 - t) + ((second >>> 8) & 255) * t);
        int b = (int) ((first & 255) * (1 - t) + (second & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private String trimToWidth(String text, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (this.font.width(text) <= maxWidth) return text;
        String ellipsis = "…";
        String value = text;
        while (!value.isEmpty() && this.font.width(value + ellipsis) > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + ellipsis;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mouseX = event.x();
        double mouseY = event.y();
        for (int i = hitTargets.size() - 1; i >= 0; i--) {
            HitTarget target = hitTargets.get(i);
            if (inside(mouseX, mouseY, target.x(), target.y(), target.width(), target.height())) {
                clickUntil.put(target.id(), System.currentTimeMillis() + 170L);
                if (target.available()) target.action().run();
                else showConnectionRequiredMessage();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void showConnectionRequiredMessage() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(
                    "Connect to a server before enabling Apex Client modules."), false);
        }
    }

    @Override
    public void onClose() {
        hoverAmounts.clear();
        clickUntil.clear();
        hitTargets.clear();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum Page {
        MOVEMENT("Movement", "Flight, speed and vehicle movement"),
        COMBAT("Combat", "Target interaction modules"),
        VISUAL("Visuals", "Entity highlighting and overlays"),
        PLAYER("Player", "Movement quality-of-life modules");

        private final String label;
        private final String description;
        private final String subtitle;

        Page(String label, String description) {
            this.label = label;
            this.description = description;
            this.subtitle = switch (this) {
                case MOVEMENT -> "MOVEMENT";
                case COMBAT -> "COMBAT";
                case VISUAL -> "RENDER";
                case PLAYER -> "UTILITY";
            };
        }
    }

    private record ModuleCard(String id, String label, String description,
                              BooleanSupplier enabled, Runnable toggle) { }

    private record HitTarget(String id, int x, int y, int width, int height,
                             boolean available, Runnable action) { }
}
