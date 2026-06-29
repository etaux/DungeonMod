package com.example.dungeonmod.service;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Remembers a pending "pair" action: a player right-clicked an entrance block and
 * must now right-click a Dungeon Core to link them.
 */
public final class PairingManager {
    private PairingManager() {}

    private static final Map<UUID, BlockPos> PENDING_ENTRANCE = new HashMap<>();
    private static final Map<UUID, BlockPos> PENDING_CHEST = new HashMap<>();
    private static final Map<UUID, BlockPos> PENDING_SPAWNER = new HashMap<>();

    public static void setPendingEntrance(UUID player, BlockPos entrance) {
        PENDING_ENTRANCE.put(player, entrance.immutable());
    }

    @Nullable
    public static BlockPos consumePendingEntrance(UUID player) {
        return PENDING_ENTRANCE.remove(player);
    }

    @Nullable
    public static BlockPos peekPendingEntrance(UUID player) {
        return PENDING_ENTRANCE.get(player);
    }

    /* ---- reward chest pairing ---- */
    public static void setPendingChest(UUID player, BlockPos chest) {
        PENDING_CHEST.put(player, chest.immutable());
    }

    @Nullable
    public static BlockPos consumePendingChest(UUID player) {
        return PENDING_CHEST.remove(player);
    }

    @Nullable
    public static BlockPos peekPendingChest(UUID player) {
        return PENDING_CHEST.get(player);
    }

    /* ---- spawner pairing ---- */
    public static void setPendingSpawner(UUID player, BlockPos spawner) {
        PENDING_SPAWNER.put(player, spawner.immutable());
    }

    @Nullable
    public static BlockPos consumePendingSpawner(UUID player) {
        return PENDING_SPAWNER.remove(player);
    }

    @Nullable
    public static BlockPos peekPendingSpawner(UUID player) {
        return PENDING_SPAWNER.get(player);
    }

    public static void clear(UUID player) {
        PENDING_ENTRANCE.remove(player);
        PENDING_CHEST.remove(player);
        PENDING_SPAWNER.remove(player);
    }
}
