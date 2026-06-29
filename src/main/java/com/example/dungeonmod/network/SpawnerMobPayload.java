package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: add or remove a mob id from a dungeon spawner's mob list.
 *
 * @param pos    spawner position
 * @param mobId  entity id (e.g. "minecraft:zombie")
 * @param add    true = add, false = remove
 */
public record SpawnerMobPayload(BlockPos pos, String mobId, boolean add) implements CustomPacketPayload {

    public static final Type<SpawnerMobPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "spawner_mob"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SpawnerMobPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeUtf(p.mobId);
                        buf.writeBoolean(p.add);
                    },
                    buf -> new SpawnerMobPayload(buf.readBlockPos(), buf.readUtf(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
