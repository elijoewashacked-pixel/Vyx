package com.apexac.player;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks bounded sessions. Bukkit Player access is restricted to the primary server thread. */
public final class PlayerTracker {
    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private volatile int maxSamplesPerPlayer;

    public PlayerTracker(int maxSamplesPerPlayer) { setMaxSamplesPerPlayer(maxSamplesPerPlayer); }

    public int getMaxSamplesPerPlayer() { return maxSamplesPerPlayer; }

    public void setMaxSamplesPerPlayer(int capacity) {
        int safe = Math.max(5, Math.min(500, capacity));
        this.maxSamplesPerPlayer = safe;
        for (PlayerSession session : sessions.values()) session.resize(safe);
    }

    public PlayerSession getOrCreate(Player player) {
        Objects.requireNonNull(player, "player");
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("PlayerTracker.getOrCreate(Player) must be called on the primary server thread.");
        }
        PlayerSession session = getOrCreate(player.getUniqueId(), player.getName());
        session.setPlayerName(player.getName());
        return session;
    }

    public PlayerSession getOrCreate(UUID playerId, String playerName) {
        Objects.requireNonNull(playerId, "playerId");
        PlayerSession session = sessions.computeIfAbsent(playerId,
                id -> new PlayerSession(id, playerName, maxSamplesPerPlayer));
        session.setPlayerName(playerName);
        return session;
    }

    public PlayerSession get(UUID playerId) { return playerId == null ? null : sessions.get(playerId); }

    public void remove(UUID playerId) {
        if (playerId == null) return;
        PlayerSession removed = sessions.remove(playerId);
        if (removed != null) removed.clearSamples();
    }

    public void clearAll() {
        for (PlayerSession session : sessions.values()) session.clearSamples();
        sessions.clear();
    }

    public int size() { return sessions.size(); }
    public Collection<PlayerSession> getAllSessions() { return List.copyOf(sessions.values()); }
}
