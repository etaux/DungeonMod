package com.example.dungeonmod.instance;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * The mod's dedicated, empty "instances" dimension where dungeon copies live.
 *
 * <p>The dimension itself is defined by the built-in datapack JSONs:
 * <ul>
 *   <li>{@code data/dungeonmod/dimension_type/instances.json}</li>
 *   <li>{@code data/dungeonmod/dimension/instances.json} (flat void generator)</li>
 * </ul>
 * These load automatically at server start, so {@link #level(MinecraftServer)}
 * returns a usable {@link ServerLevel}.
 */
public final class InstanceDimension {
    private InstanceDimension() {}

    /** ResourceLocation of the instances dimension/level. */
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "instances");

    /** ResourceKey of the instances level. */
    public static final ResourceKey<Level> LEVEL_KEY =
            ResourceKey.create(Registries.DIMENSION, ID);

    /** @return the instances ServerLevel, or null if it isn't loaded (datapack missing/disabled). */
    @Nullable
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(LEVEL_KEY);
    }
}
