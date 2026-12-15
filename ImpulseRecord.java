package com.apexac.check;

import com.apexac.combat.CombatAction;
import com.apexac.packet.PacketSample;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Event-driven detection contract. Implementations must be conservative and side-effect free. */
public interface DetectionCheck extends Check {
    default void onSwing(Player player, CombatAction action) { }
    default void onConfirmedHit(Player attacker, Entity target, CombatAction action) { }
    default void onPacket(Player player, PacketSample sample) { }
    default void onQuit(UUID playerId) { }
    default void clear() { }
}
