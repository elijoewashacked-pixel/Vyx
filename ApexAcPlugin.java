package com.apex.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * APEX Client gameplay modules for private, consent-based Minecraft testing.
 * This mod does not include anti-cheat bypass, stealth networking, or external
 * process execution. Server-authoritative checks may reject client-side changes.
 */
public final class ApexClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("apex", "client")
    );

    private static final KeyMapping OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.apex.open_menu", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY)
    );

    private static boolean flyEnabled;
    private static boolean speedEnabled;
    private static boolean highJumpEnabled;
    private static boolean spiderEnabled;
    private static boolean noFallEnabled;
    private static boolean autoSprintEnabled;
    private static boolean triggerBotEnabled;
    private static boolean reachEnabled;
    private static boolean boatFlyEnabled;
    private static boolean espEnabled;

    private static int triggerBotTicks;
    private static boolean jumpWasDown;

    private static boolean changedPlayerGravity;
    private static LocalPlayer gravityOwner;

    private static LocalPlayer reachOwner;
    private static AttributeInstance reachAttribute;
    private static double originalReachBase;

    private static AbstractBoat boatGravityOwner;
    private static boolean originalBoatNoGravity;

    private static final Map<Entity, Boolean> ORIGINAL_GLOW = new WeakHashMap<>();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tickModules(client);
            while (OPEN_MENU.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new ApexClientScreen());
                }
            }
        });

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("apex", "active_modules"),
                ApexHud::render
        );
    }

    static boolean canToggle(Minecraft client) {
        return client.player != null && client.getConnection() != null;
    }

    static boolean isFlyEnabled() { return flyEnabled; }
    static boolean isSpeedEnabled() { return speedEnabled; }
    static boolean isHighJumpEnabled() { return highJumpEnabled; }
    static boolean isSpiderEnabled() { return spiderEnabled; }
    static boolean isNoFallEnabled() { return noFallEnabled; }
    static boolean isAutoSprintEnabled() { return autoSprintEnabled; }
    static boolean isTriggerBotEnabled() { return triggerBotEnabled; }
    static boolean isReachEnabled() { return reachEnabled; }
    static boolean isBoatFlyEnabled() { return boatFlyEnabled; }
    static boolean isEspEnabled() { return espEnabled; }

    static void toggleFly() { flyEnabled = !flyEnabled; }
    static void toggleSpeed() { speedEnabled = !speedEnabled; }
    static void toggleHighJump() { highJumpEnabled = !highJumpEnabled; }
    static void toggleSpider() { spiderEnabled = !spiderEnabled; }
    static void toggleNoFall() { noFallEnabled = !noFallEnabled; }
    static void toggleAutoSprint() { autoSprintEnabled = !autoSprintEnabled; }
    static void toggleTriggerBot() { triggerBotEnabled = !triggerBotEnabled; triggerBotTicks = 0; }
    static void toggleReach() { reachEnabled = !reachEnabled; }
    static void toggleBoatFly() { boatFlyEnabled = !boatFlyEnabled; }
    static void toggleEsp() { espEnabled = !espEnabled; }

    static int activeModuleCount() {
        int count = 0;
        if (flyEnabled) count++;
        if (speedEnabled) count++;
        if (highJumpEnabled) count++;
        if (spiderEnabled) count++;
        if (noFallEnabled) count++;
        if (autoSprintEnabled) count++;
        if (triggerBotEnabled) count++;
        if (reachEnabled) count++;
        if (boatFlyEnabled) count++;
        if (espEnabled) count++;
        return count;
    }

    static String[] activeModuleNames() {
        String[] names = new String[activeModuleCount()];
        int i = 0;
        if (flyEnabled) names[i++] = "Fly";
        if (speedEnabled) names[i++] = "Speed";
        if (highJumpEnabled) names[i++] = "High Jump";
        if (spiderEnabled) names[i++] = "Spider";
        if (noFallEnabled) names[i++] = "NoFall";
        if (autoSprintEnabled) names[i++] = "AutoSprint";
        if (triggerBotEnabled) names[i++] = "TriggerBot";
        if (reachEnabled) names[i++] = "Reach";
        if (boatFlyEnabled) names[i++] = "BoatFly";
        if (espEnabled) names[i] = "ESP";
        return names;
    }

    private static void tickModules(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            restorePlayerGravity();
            restoreReach();
            restoreBoatGravity();
            restoreEsp();
            disableAll();
            jumpWasDown = false;
            return;
        }

        if (gravityOwner != null && gravityOwner != player) restorePlayerGravity();

        // Fly: locally remove gravity and use jump/sneak as vertical controls.
        if (flyEnabled) {
            if (!player.isNoGravity()) {
                player.setNoGravity(true);
                changedPlayerGravity = true;
                gravityOwner = player;
            }
            Vec3 velocity = player.getDeltaMovement();
            double vertical = 0.0;
            if (client.options.keyJump.isDown()) vertical += 0.24;
            if (client.options.keyShift.isDown()) vertical -= 0.24;
            player.setDeltaMovement(velocity.x, vertical, velocity.z);
        } else {
            restorePlayerGravity();
        }

        // Speed: bounded horizontal acceleration in the player's input direction.
        if (speedEnabled) {
            double forward = (client.options.keyUp.isDown() ? 1.0 : 0.0)
                    - (client.options.keyDown.isDown() ? 1.0 : 0.0);
            double strafe = (client.options.keyRight.isDown() ? 1.0 : 0.0)
                    - (client.options.keyLeft.isDown() ? 1.0 : 0.0);
            double length = Math.sqrt(forward * forward + strafe * strafe);
            if (length > 0.0) {
                forward /= length;
                strafe /= length;
                double yaw = Math.toRadians(player.getYRot());
                double dirX = strafe * Math.cos(yaw) - forward * Math.sin(yaw);
                double dirZ = forward * Math.cos(yaw) + strafe * Math.sin(yaw);
                Vec3 velocity = player.getDeltaMovement();
                double vx = velocity.x + dirX * 0.055;
                double vz = velocity.z + dirZ * 0.055;
                double horizontal = Math.sqrt(vx * vx + vz * vz);
                double maxHorizontal = 0.78;
                if (horizontal > maxHorizontal) {
                    double scale = maxHorizontal / horizontal;
                    vx *= scale;
                    vz *= scale;
                }
                player.setDeltaMovement(vx, velocity.y, vz);
            }
        }

        boolean jumpDown = client.options.keyJump.isDown();
        if (highJumpEnabled && jumpDown && !jumpWasDown && player.onGround()) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, 0.86, velocity.z);
        }

        // Spider: apply a modest upward impulse while moving into a wall.
        if (spiderEnabled && player.horizontalCollision
                && (client.options.keyUp.isDown() || client.options.keyJump.isDown())) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.20), velocity.z);
        }

        if (noFallEnabled) player.fallDistance = 0.0f;

        if (autoSprintEnabled && (client.options.keyUp.isDown() || client.options.keyDown.isDown())) {
            player.setSprinting(true);
        }

        updateReach(player);
        updateBoatFly(player, client);
        updateEsp(client, player);
        updateTriggerBot(client, player);

        jumpWasDown = jumpDown;
    }

    private static void updateTriggerBot(Minecraft client, LocalPlayer player) {
        if (!triggerBotEnabled || client.gameMode == null) {
            triggerBotTicks = 0;
            return;
        }
        if (client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            if (target != player && target.isAlive()) {
                triggerBotTicks++;
                if (triggerBotTicks >= 2) {
                    triggerBotTicks = 0;
                    client.gameMode.attack(player, target);
                    player.swing(InteractionHand.MAIN_HAND);
                }
                return;
            }
        }
        triggerBotTicks = 0;
    }

    private static void updateReach(LocalPlayer player) {
        if (!reachEnabled) {
            restoreReach();
            return;
        }
        if (reachOwner != null && reachOwner != player) restoreReach();
        AttributeInstance attribute = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (attribute == null) return;
        if (reachOwner == null) {
            reachOwner = player;
            reachAttribute = attribute;
            originalReachBase = attribute.getBaseValue();
        }
        // Client-side attribute extension only. Server-side distance validation remains authoritative.
        attribute.setBaseValue(Math.max(originalReachBase, 6.0));
    }

    private static void updateBoatFly(LocalPlayer player, Minecraft client) {
        if (!boatFlyEnabled || !(player.getVehicle() instanceof AbstractBoat boat)) {
            restoreBoatGravity();
            return;
        }
        if (boatGravityOwner != null && boatGravityOwner != boat) restoreBoatGravity();
        if (boatGravityOwner == null) {
            boatGravityOwner = boat;
            originalBoatNoGravity = boat.isNoGravity();
        }
        boat.setNoGravity(true);

        double forward = (client.options.keyUp.isDown() ? 1.0 : 0.0)
                - (client.options.keyDown.isDown() ? 1.0 : 0.0);
        double strafe = (client.options.keyRight.isDown() ? 1.0 : 0.0)
                - (client.options.keyLeft.isDown() ? 1.0 : 0.0);
        double length = Math.sqrt(forward * forward + strafe * strafe);
        Vec3 old = boat.getDeltaMovement();
        double vx = old.x * 0.90;
        double vz = old.z * 0.90;
        if (length > 0.0) {
            forward /= length;
            strafe /= length;
            double yaw = Math.toRadians(player.getYRot());
            vx = (strafe * Math.cos(yaw) - forward * Math.sin(yaw)) * 0.42;
            vz = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * 0.42;
        }
        double vy = client.options.keyJump.isDown() ? 0.28
                : client.options.keyShift.isDown() ? -0.28 : 0.0;
        boat.setDeltaMovement(vx, vy, vz);
    }

    private static void updateEsp(Minecraft client, LocalPlayer player) {
        if (!espEnabled || client.level == null) {
            restoreEsp();
            return;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == player || !entity.isAlive()) continue;
            ORIGINAL_GLOW.putIfAbsent(entity, entity.hasGlowingTag());
            entity.setGlowingTag(true);
        }
    }

    private static void restorePlayerGravity() {
        if (changedPlayerGravity && gravityOwner != null) gravityOwner.setNoGravity(false);
        changedPlayerGravity = false;
        gravityOwner = null;
    }

    private static void restoreReach() {
        if (reachAttribute != null) reachAttribute.setBaseValue(originalReachBase);
        reachAttribute = null;
        reachOwner = null;
    }

    private static void restoreBoatGravity() {
        if (boatGravityOwner != null) boatGravityOwner.setNoGravity(originalBoatNoGravity);
        boatGravityOwner = null;
    }

    private static void restoreEsp() {
        for (Map.Entry<Entity, Boolean> entry : ORIGINAL_GLOW.entrySet()) {
            Entity entity = entry.getKey();
            if (entity != null) entity.setGlowingTag(entry.getValue());
        }
        ORIGINAL_GLOW.clear();
    }

    private static void disableAll() {
        flyEnabled = false;
        speedEnabled = false;
        highJumpEnabled = false;
        spiderEnabled = false;
        noFallEnabled = false;
        autoSprintEnabled = false;
        triggerBotEnabled = false;
        reachEnabled = false;
        boatFlyEnabled = false;
        espEnabled = false;
        triggerBotTicks = 0;
    }
}
