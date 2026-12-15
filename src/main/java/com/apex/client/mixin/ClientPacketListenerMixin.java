package com.apex.client.mixin;

import com.apex.client.ApexClient;
import com.apex.client.module.ModuleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies Velocity once to the incoming server velocity update for the local player. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "handleSetEntityMotion", at = @At("TAIL"))
    private void apex$reducePlayerKnockback(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
        if (!ApexClient.isEnabled("Velocity")) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        Entity entity = client.level.getEntity(packet.getId());
        if (entity != client.player) return;

        double factor = Math.max(0.0, Math.min(1.0, ModuleRegistry.velocityMultiplier));
        Vec3 motion = entity.getDeltaMovement();
        entity.setDeltaMovement(motion.x * factor, motion.y * factor, motion.z * factor);
    }
}
