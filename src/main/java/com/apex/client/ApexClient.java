package com.apex.client;

import com.apex.client.config.ClientConfig;
import com.apex.client.gui.ApexClientScreen;
import com.apex.client.module.Module;
import com.apex.client.module.ModuleRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class ApexClient implements ClientModInitializer {
    private static KeyMapping openMenu;
    private static final Map<Entity, Boolean> ORIGINAL_GLOW = new WeakHashMap<>();
    private static int triggerDelay;
    private static int triggerCooldown;
    private static boolean jumpWasDown;
    private static double originalReach = Double.NaN;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("apex", "client"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.apex.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ClientConfig.load();
        ApexHud.register();
        ClientTickEvents.END_CLIENT_TICK.register(ApexClient::tick);
    }

    private static void tick(Minecraft client) {
        while (openMenu.consumeClick()) client.setScreen(new ApexClientScreen());
        if (client.player == null || client.level == null) {
            restoreReach();
            restoreGlow();
            return;
        }
        LocalPlayer player = client.player;
        movement(client, player);
        combat(client, player);
        visuals(client, player);
    }

    private static void movement(Minecraft client, LocalPlayer player) {
        if (enabled("Fly")) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.getAbilities().setFlyingSpeed(0.08f);
            player.onUpdateAbilities();
        }
        if (enabled("Speed") && player.zza != 0 || enabled("Speed") && player.xxa != 0) {
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x * 1.12, velocity.y, velocity.z * 1.12);
        }
        boolean jumpDown = client.options.keyJump.isDown();
        if (enabled("High Jump") && jumpDown && !jumpWasDown && player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().x, 0.72, player.getDeltaMovement().z);
        }
        jumpWasDown = jumpDown;
        if (enabled("Spider") && player.horizontalCollision && !player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().x, 0.20, player.getDeltaMovement().z);
        }
        if (enabled("NoFall")) player.fallDistance = 0;
        if (enabled("AutoSprint") && (player.zza > 0 || player.xxa != 0)) player.setSprinting(true);
        if (enabled("BoatFly") && player.getVehicle() instanceof Boat boat) {
            boat.setNoGravity(true);
            if (client.options.keyJump.isDown()) boat.setDeltaMovement(boat.getDeltaMovement().add(0, 0.12, 0));
            if (client.options.keyShift.isDown()) boat.setDeltaMovement(boat.getDeltaMovement().add(0, -0.12, 0));
        }
        if (enabled("Reach")) {
            var attribute = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            if (attribute != null) {
                if (Double.isNaN(originalReach)) originalReach = attribute.getBaseValue();
                attribute.setBaseValue(Math.max(originalReach, 6.0));
            }
        } else restoreReach();
    }

    private static void combat(Minecraft client, LocalPlayer player) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (!enabled("TriggerBot") || client.gameMode == null || triggerCooldown > 0) return;
        HitResult hit = client.hitResult;
        if (!(hit instanceof EntityHitResult entityHit)) return;
        Entity target = entityHit.getEntity();
        if (!(target instanceof LivingEntity living) || !living.isAlive() || target == player) return;
        if (player.getAttackStrengthScale(0.0f) < 0.92f) return;
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        int min = Math.max(0, ModuleRegistry.triggerDelayMin);
        int max = Math.max(min, ModuleRegistry.triggerDelayMax);
        triggerCooldown = ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private static void visuals(Minecraft client, LocalPlayer player) {
        if (!enabled("ESP")) { restoreGlow(); return; }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == player || !(entity instanceof LivingEntity) || entity.isRemoved()) continue;
            ORIGINAL_GLOW.putIfAbsent(entity, entity.hasGlowingTag());
            entity.setGlowingTag(true);
        }
    }

    private static boolean enabled(String name) {
        Module module = ModuleRegistry.get(name);
        return module != null && module.enabled();
    }

    private static void restoreReach() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || Double.isNaN(originalReach)) return;
        var attribute = client.player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (attribute != null) attribute.setBaseValue(originalReach);
        originalReach = Double.NaN;
    }

    private static void restoreGlow() {
        ORIGINAL_GLOW.forEach((entity, wasGlowing) -> {
            if (entity != null && !entity.isRemoved()) entity.setGlowingTag(wasGlowing);
        });
        ORIGINAL_GLOW.clear();
    }
}
