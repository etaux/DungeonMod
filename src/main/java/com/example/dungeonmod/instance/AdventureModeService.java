package com.example.dungeonmod.instance;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Forces players into Adventure mode while they are inside the instances dimension,
 * and restores their previous game mode when they leave (or log out).
 *
 * <p>Players in Creative or Spectator are left untouched (typically admins). The
 * previous mode is remembered per-UUID so it can be restored exactly.
 */
public final class AdventureModeService {
    private AdventureModeService() {}

    /** player UUID -> game mode they had before entering the instances dimension. */
    private static final Map<UUID, GameType> PREVIOUS = new HashMap<>();

    private static long last = 0;

    /** Called each server tick (throttled). Syncs game modes with dimension presence. */
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now - last < 10L) return; // a few times per second is plenty
        last = now;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean inInstances = p.level().dimension().equals(InstanceDimension.LEVEL_KEY);
            GameType current = p.gameMode.getGameModeForPlayer();

            if (inInstances) {
                // Don't touch admins in creative/spectator.
                if (current == GameType.CREATIVE || current == GameType.SPECTATOR) continue;
                if (current != GameType.ADVENTURE) {
                    PREVIOUS.putIfAbsent(p.getUUID(), current);
                    p.setGameMode(GameType.ADVENTURE);
                }
            } else {
                // Left the instances dimension → restore the remembered mode.
                GameType prev = PREVIOUS.remove(p.getUUID());
                if (prev != null && current == GameType.ADVENTURE) {
                    p.setGameMode(prev);
                }
            }
        }
    }

    /** Restore (or drop) the remembered mode for a player — used on logout/cleanup. */
    public static void onLogout(ServerPlayer player) {
        GameType prev = PREVIOUS.remove(player.getUUID());
        // If they log out while inside an instance in adventure, restore so they don't
        // reconnect stuck in adventure outside a dungeon.
        if (prev != null && player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE
                && !player.level().dimension().equals(InstanceDimension.LEVEL_KEY)) {
            player.setGameMode(prev);
        }
    }

    /** Force-restore a specific player's mode immediately (e.g. on dungeon exit). */
    public static void restoreNow(ServerPlayer player) {
        GameType prev = PREVIOUS.remove(player.getUUID());
        if (prev != null && player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) {
            player.setGameMode(prev);
        }
    }
}
