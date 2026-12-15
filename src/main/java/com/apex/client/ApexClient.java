package com.apex.client;

import com.apex.client.config.ClientConfig;
import com.apex.client.gui.ApexClientScreen;
import com.apex.client.module.Module;
import com.apex.client.module.ModuleRegistry;
import com.apex.client.render.ApexWorldRenderer;
import com.apex.client.mixin.FoodDataAccessor;
import com.apex.client.mixin.GameModeAccessor;
import com.apex.client.mixin.MinecraftAccessor;
import com.apex.client.mixin.OptionInstanceAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.WeakHashMap;

/** Main client-side module controller. All enabled modules are serviced from the client tick. */
public final class ApexClient implements ClientModInitializer {
    private static KeyMapping openMenu;
    private static final Map<Entity, Boolean> ORIGINAL_GLOW = new WeakHashMap<>();

    private static int triggerCooldown;
    private static int auraCooldown;
    private static int clickerCooldown;
    private static boolean jumpWasDown;

    private static LocalPlayer controlledPlayer;
    private static LocalPlayer statePlayer;
    private static Boat controlledBoat;
    private static boolean originalBoatNoGravity;
    private static boolean originalMayfly;
    private static boolean originalFlying;
    private static float originalFlySpeed;

    private static double originalReach = Double.NaN;
    private static double originalBlockReach = Double.NaN;
    private static double originalStepHeight = Double.NaN;
    private static double originalFallMultiplier = Double.NaN;
    private static double originalMovementSpeed = Double.NaN;
    private static double originalBlockBreakSpeed = Double.NaN;
    private static double originalGamma = Double.NaN;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("apex", "client"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.apex.open_menu", InputConstantsType.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ClientConfig.load();
        ApexHud.register();
        ApexWorldRenderer.register();
        ClientTickEvents.END_CLIENT_TICK.register(ApexClient::tick);
    }

    private static void tick(Minecraft client) {
        // Attribute snapshots belong to a specific player instance. Restore the old
        // instance before switching worlds/respawning so values never leak to a new player.
        if (client.player != statePlayer) {
            if (statePlayer != null) restoreTemporaryOverrides(client, statePlayer);
            statePlayer = client.player;
            resetAttributeSnapshots();
        }

        while (openMenu.consumeClick()) client.setScreen(new ApexClientScreen());
        if (client.player == null || client.level == null) {
            restoreClientOverrides(client);
            restoreGlow();
            return;
        }

        LocalPlayer player = client.player;
        if (client.screen != null && !(client.screen instanceof ApexClientScreen)) {
            // Do not trigger movement/combat modules while another screen is open.
            restoreTemporaryOverrides(client, player);
            return;
        }

        movement(client, player);
        playerModules(client, player);
        combat(client, player);
        visuals(client, player);
    }

    private static void movement(Minecraft client, LocalPlayer player) {
        updateFlight(player);

        setAttribute(player, Attributes.MOVEMENT_SPEED, isEnabled("Speed"),
                ModuleRegistry.speedMultiplier, false);

        boolean jumpDown = client.options.keyJump.isDown();
        if (isEnabled("High Jump") && jumpDown && !jumpWasDown && player.onGround()) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x,
                    Math.max(0.42, Math.min(2.5, ModuleRegistry.highJumpVelocity)), velocity.z);
        }
        jumpWasDown = jumpDown;

        if (isEnabled("Spider") && player.horizontalCollision && !player.onGround()
                && (player.input.getMoveVector().x != 0.0f
                || player.input.getMoveVector().y != 0.0f || jumpDown)) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.20), velocity.z);
        }

        setAttribute(player, Attributes.STEP_HEIGHT, isEnabled("Step"), 1.0, true);
        setAttribute(player, Attributes.FALL_DAMAGE_MULTIPLIER, isEnabled("NoFall"), 0.0, false);
        if (isEnabled("NoFall")) player.fallDistance = 0.0f;

        if (isEnabled("Jesus") && player.isInWater() && !player.isUnderWater()) {
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.08), velocity.z);
            player.fallDistance = 0.0f;
        }

        if (isEnabled("AutoSprint") && player.input.hasForwardImpulse()
                && player.getFoodData().getFoodLevel() > 6) {
            player.setSprinting(true);
        }

        updateBoatFly(client, player);

        updateReach(player);
    }

    private static void updateBoatFly(Minecraft client, LocalPlayer player) {
        if (isEnabled("BoatFly") && player.getVehicle() instanceof Boat boat) {
            if (controlledBoat != boat) {
                restoreControlledBoat();
                controlledBoat = boat;
                originalBoatNoGravity = boat.isNoGravity();
            }
            boat.setNoGravity(true);
            double vertical = 0.0;
            if (client.options.keyJump.isDown()) vertical += 0.12;
            if (client.options.keyShift.isDown()) vertical -= 0.12;
            Vec3 velocity = boat.getDeltaMovement();
            boat.setDeltaMovement(velocity.x, vertical, velocity.z);
        } else {
            restoreControlledBoat();
        }
    }

    private static void restoreControlledBoat() {
        if (controlledBoat != null) controlledBoat.setNoGravity(originalBoatNoGravity);
        controlledBoat = null;
        originalBoatNoGravity = false;
    }

    private static void updateFlight(LocalPlayer player) {
        if (isEnabled("Fly")) {
            if (controlledPlayer != player) {
                controlledPlayer = player;
                originalMayfly = player.getAbilities().mayfly;
                originalFlying = player.getAbilities().flying;
                originalFlySpeed = player.getAbilities().getFlyingSpeed();
            }
            boolean changed = false;
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                changed = true;
            }
            if (!player.getAbilities().flying) {
                player.getAbilities().flying = true;
                changed = true;
            }
            float desiredSpeed = Math.max(0.01f, Math.min(0.5f, ModuleRegistry.flySpeed));
            if (Math.abs(player.getAbilities().getFlyingSpeed() - desiredSpeed) > 0.0001f) {
                player.getAbilities().setFlyingSpeed(desiredSpeed);
                changed = true;
            }
            if (changed) player.onUpdateAbilities();
        } else {
            restoreFlight(player);
        }
    }

    private static void playerModules(Minecraft client, LocalPlayer player) {
        if (isEnabled("FastPlace")) {
            ((MinecraftAccessor) client).apex$setRightClickDelay(0);
        }
        setAttribute(player, Attributes.BLOCK_BREAK_SPEED, isEnabled("FastBreak"), 8.0, false);
        if (isEnabled("FastBreak") && client.gameMode != null) {
            ((GameModeAccessor) client.gameMode).apex$setDestroyDelay(0);
        }
        if (isEnabled("AntiHunger")) {
            ((FoodDataAccessor) player.getFoodData()).apex$setExhaustionLevel(0.0f);
        }
    }

    private static void combat(Minecraft client, LocalPlayer player) {
        if (triggerCooldown > 0) triggerCooldown--;
        if (auraCooldown > 0) auraCooldown--;
        if (clickerCooldown > 0) clickerCooldown--;

        if (client.screen != null || client.gameMode == null) return;

        if (isEnabled("Aim Assist")) aimAssist(client, player);

        boolean attackedThisTick = false;
        if (isEnabled("KillAura") && auraCooldown <= 0) {
            LivingEntity target = findAuraTarget(client, player);
            if (target != null && attackReady(player)) {
                aimAt(player, target, 1.0f);
                attack(client, player, target);
                attackedThisTick = true;
                auraCooldown = Math.max(1, Math.min(20, ModuleRegistry.auraDelayTicks));
            }
        }

        if (!attackedThisTick && isEnabled("TriggerBot") && triggerCooldown <= 0
                && client.hitResult instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            if (validTarget(target, player) && player.hasLineOfSight(target) && attackReady(player)) {
                attack(client, player, (LivingEntity) target);
                attackedThisTick = true;
                // Keep trigger timing explicit and bounded for repeatable anti-cheat tests.
                // A minimum of one tick prevents accidental zero-delay repeated attacks.
                int min = Math.max(1, Math.min(20, ModuleRegistry.triggerDelayMin));
                int max = Math.max(min, Math.min(20, ModuleRegistry.triggerDelayMax));
                // Use the midpoint of the configured interval for reproducible AC test runs.
                triggerCooldown = min + (max - min) / 2;
            }
        }

        if (!attackedThisTick && isEnabled("AutoClicker") && client.options.keyAttack.isDown()
                && clickerCooldown <= 0 && client.hitResult instanceof EntityHitResult hit
                && validTarget(hit.getEntity(), player) && player.hasLineOfSight(hit.getEntity())
                && attackReady(player)) {
            attack(client, player, (LivingEntity) hit.getEntity());
            clickerCooldown = Math.max(1, Math.min(20, ModuleRegistry.autoClickerDelayTicks));
        }
    }

    private static boolean attackReady(LocalPlayer player) {
        float threshold = Math.max(0.0f, Math.min(1.0f, ModuleRegistry.attackCooldownThreshold));
        return player.getAttackStrengthScale(0.0f) >= threshold;
    }

    private static void attack(Minecraft client, LocalPlayer player, LivingEntity target) {
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
    }

    private static boolean validTarget(Entity target, LocalPlayer player) {
        return target != null && target != player && target instanceof LivingEntity living
                && living.isAlive() && !living.isRemoved() && !living.isSpectator();
    }

    private static LivingEntity findAuraTarget(Minecraft client, LocalPlayer player) {
        LivingEntity best = null;
        double range = Math.max(2.0, Math.min(8.0, ModuleRegistry.auraRange));
        double bestDistance = range * range;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!validTarget(entity, player)) continue;
            double distance = entity.distanceToSqr(player);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = (LivingEntity) entity;
            }
        }
        return best;
    }

    private static void aimAssist(Minecraft client, LocalPlayer player) {
        LivingEntity best = null;
        double bestAngle = Math.max(1.0, Math.min(180.0, ModuleRegistry.aimAssistFov));
        double range = Math.max(2.0, Math.min(16.0, ModuleRegistry.aimAssistRange));
        double maxDistanceSq = range * range;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!validTarget(entity, player) || entity.distanceToSqr(player) > maxDistanceSq
                    || !player.hasLineOfSight(entity)) continue;
            float[] desired = rotationsTo(player, entity);
            double yaw = Math.abs(Mth.wrapDegrees(desired[0] - player.getYRot()));
            double pitch = Math.abs(Mth.wrapDegrees(desired[1] - player.getXRot()));
            double angle = Math.sqrt(yaw * yaw + pitch * pitch);
            if (angle < bestAngle) {
                bestAngle = angle;
                best = (LivingEntity) entity;
            }
        }
        if (best != null) smoothAimAt(player, best, ModuleRegistry.aimAssistStrength);
    }

    /** Gentle aim-assist path: low gain plus a hard angular step cap each client tick. */
    private static void smoothAimAt(LocalPlayer player, Entity target, float strength) {
        float[] desired = rotationsTo(player, target);
        float yawDelta = Mth.wrapDegrees(desired[0] - player.getYRot());
        float pitchDelta = Mth.wrapDegrees(desired[1] - player.getXRot());
        float gain = Mth.clamp(strength, 0.025f, 0.10f);
        float yawStep = Mth.clamp(yawDelta * gain, -2.0f, 2.0f);
        float pitchStep = Mth.clamp(pitchDelta * gain, -1.25f, 1.25f);
        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90.0f, 90.0f));
        player.setYHeadRot(player.getYRot());
    }

    private static void aimAt(LocalPlayer player, Entity target, float strength) {
        float[] desired = rotationsTo(player, target);
        float yaw = Mth.wrapDegrees(desired[0] - player.getYRot());
        float pitch = Mth.wrapDegrees(desired[1] - player.getXRot());
        player.setYRot(player.getYRot() + yaw * strength);
        player.setXRot(Mth.clamp(player.getXRot() + pitch * strength, -90.0f, 90.0f));
        player.setYHeadRot(player.getYRot());
    }

    private static float[] rotationsTo(LocalPlayer player, Entity target) {
        Vec3 delta = target.getEyePosition().subtract(player.getEyePosition());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.atan2(delta.z, delta.x) * (180.0 / Math.PI)) - 90.0f;
        float pitch = (float) (-Math.atan2(delta.y, horizontal) * (180.0 / Math.PI));
        return new float[]{yaw, pitch};
    }

    private static void visuals(Minecraft client, LocalPlayer player) {
        if (!isEnabled("ESP")) {
            restoreGlow();
        } else {
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity == player || !(entity instanceof LivingEntity) || entity.isRemoved()) continue;
                ORIGINAL_GLOW.putIfAbsent(entity, entity.hasGlowingTag());
                entity.setGlowingTag(true);
            }
        }

        if (isEnabled("Fullbright")) {
            if (Double.isNaN(originalGamma)) originalGamma = client.options.gamma().get();
            // Vanilla's 1.0 value is only the normal brightness-slider ceiling.
            // Gamma values above 1.0 provide the extended client-side fullbright boost.
            setExtendedGamma(client, Math.max(1.0, Math.min(15.0, ModuleRegistry.fullbrightGamma)));
        } else if (!Double.isNaN(originalGamma)) {
            setExtendedGamma(client, originalGamma);
            originalGamma = Double.NaN;
        }
    }

    private static void updateReach(LocalPlayer player) {
        boolean enabled = isEnabled("Reach");
        double range = Math.max(3.0, Math.min(12.0, ModuleRegistry.reachDistance));
        setAttribute(player, Attributes.ENTITY_INTERACTION_RANGE, enabled, range, false);
        setAttribute(player, Attributes.BLOCK_INTERACTION_RANGE, enabled, range, false);
    }

    private static void setAttribute(LocalPlayer player, Holder<Attribute> holder,
                                     boolean enabled, double value, boolean step) {
        AttributeInstance attribute = player.getAttribute(holder);
        if (attribute == null) return;
        if (enabled) {
            if (step) {
                if (Double.isNaN(originalStepHeight)) originalStepHeight = attribute.getBaseValue();
            } else if (holder == Attributes.FALL_DAMAGE_MULTIPLIER) {
                if (Double.isNaN(originalFallMultiplier)) originalFallMultiplier = attribute.getBaseValue();
            } else if (holder == Attributes.ENTITY_INTERACTION_RANGE) {
                if (Double.isNaN(originalReach)) originalReach = attribute.getBaseValue();
            } else if (holder == Attributes.BLOCK_INTERACTION_RANGE) {
                if (Double.isNaN(originalBlockReach)) originalBlockReach = attribute.getBaseValue();
            } else if (holder == Attributes.MOVEMENT_SPEED) {
                if (Double.isNaN(originalMovementSpeed)) originalMovementSpeed = attribute.getBaseValue();
                value = originalMovementSpeed * Math.max(1.0, Math.min(3.0, value));
            } else if (holder == Attributes.BLOCK_BREAK_SPEED) {
                if (Double.isNaN(originalBlockBreakSpeed)) originalBlockBreakSpeed = attribute.getBaseValue();
                value = originalBlockBreakSpeed * Math.max(1.0, Math.min(20.0, value));
            }
            attribute.setBaseValue(value);
        } else {
            if (step && !Double.isNaN(originalStepHeight)) {
                attribute.setBaseValue(originalStepHeight);
                originalStepHeight = Double.NaN;
            } else if (holder == Attributes.FALL_DAMAGE_MULTIPLIER && !Double.isNaN(originalFallMultiplier)) {
                attribute.setBaseValue(originalFallMultiplier);
                originalFallMultiplier = Double.NaN;
            } else if (holder == Attributes.ENTITY_INTERACTION_RANGE && !Double.isNaN(originalReach)) {
                attribute.setBaseValue(originalReach);
                originalReach = Double.NaN;
            } else if (holder == Attributes.BLOCK_INTERACTION_RANGE && !Double.isNaN(originalBlockReach)) {
                attribute.setBaseValue(originalBlockReach);
                originalBlockReach = Double.NaN;
            } else if (holder == Attributes.MOVEMENT_SPEED && !Double.isNaN(originalMovementSpeed)) {
                attribute.setBaseValue(originalMovementSpeed);
                originalMovementSpeed = Double.NaN;
            } else if (holder == Attributes.BLOCK_BREAK_SPEED && !Double.isNaN(originalBlockBreakSpeed)) {
                attribute.setBaseValue(originalBlockBreakSpeed);
                originalBlockBreakSpeed = Double.NaN;
            }
        }
    }

    private static void restoreTemporaryOverrides(Minecraft client, LocalPlayer player) {
        restoreFlight(player);
        restoreControlledBoat();
        setAttribute(player, Attributes.STEP_HEIGHT, false, 1.0, true);
        setAttribute(player, Attributes.FALL_DAMAGE_MULTIPLIER, false, 1.0, false);
        setAttribute(player, Attributes.ENTITY_INTERACTION_RANGE, false, 3.0, false);
        setAttribute(player, Attributes.BLOCK_INTERACTION_RANGE, false, 4.5, false);
        setAttribute(player, Attributes.MOVEMENT_SPEED, false, 1.0, false);
        setAttribute(player, Attributes.BLOCK_BREAK_SPEED, false, 1.0, false);
        if (!Double.isNaN(originalGamma)) {
            setExtendedGamma(client, originalGamma);
            originalGamma = Double.NaN;
        }
        restoreGlow();
    }

    private static void restoreFlight(LocalPlayer player) {
        if (controlledPlayer == player) {
            player.getAbilities().mayfly = originalMayfly;
            player.getAbilities().flying = originalFlying;
            player.getAbilities().setFlyingSpeed(originalFlySpeed);
            player.onUpdateAbilities();
            controlledPlayer = null;
        }
    }

    private static void resetAttributeSnapshots() {
        originalReach = Double.NaN;
        originalBlockReach = Double.NaN;
        originalStepHeight = Double.NaN;
        originalFallMultiplier = Double.NaN;
        originalMovementSpeed = Double.NaN;
        originalBlockBreakSpeed = Double.NaN;
    }

    private static void restoreClientOverrides(Minecraft client) {
        if (controlledPlayer != null) restoreFlight(controlledPlayer);
        restoreControlledBoat();
        LocalPlayer player = client.player;
        if (player != null) restoreTemporaryOverrides(client, player);
        if (!Double.isNaN(originalGamma)) {
            setExtendedGamma(client, originalGamma);
            originalGamma = Double.NaN;
        }
    }

    @SuppressWarnings("unchecked")
    private static void setExtendedGamma(Minecraft client, double gamma) {
        ((OptionInstanceAccessor<Double>) (Object) client.options.gamma()).apex$setValue(gamma);
    }

    private static void restoreGlow() {
        ORIGINAL_GLOW.forEach((entity, wasGlowing) -> {
            if (entity != null && !entity.isRemoved()) entity.setGlowingTag(wasGlowing);
        });
        ORIGINAL_GLOW.clear();
    }

    public static boolean isEnabled(String name) {
        Module module = ModuleRegistry.get(name);
        return module != null && module.enabled();
    }

    /** Small wrapper avoids depending on a keyboard enum that changed names in older mappings. */
    private static final class InputConstantsType {
        private static final com.mojang.blaze3d.platform.InputConstants.Type KEYSYM =
                com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM;
    }
}
