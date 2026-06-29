package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set the numeric config of a dungeon spawner.
 *
 * @param pos               spawner position
 * @param mobsPerWave       mobs spawned per wave
 * @param waveCount         number of waves (0 = infinite)
 * @param waveIntervalTicks delay between waves (ticks)
 * @param spawnRange        horizontal spread radius (blocks)
 */
public record SetSpawnerConfigPayload(BlockPos pos, int mobsPerWave, int waveCount,
                                      int waveIntervalTicks, double spawnRange)
        implements CustomPacketPayload {

    public static final Type<SetSpawnerConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "set_spawner_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetSpawnerConfigPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeVarInt(p.mobsPerWave);
                        buf.writeVarInt(p.waveCount);
                        buf.writeVarInt(p.waveIntervalTicks);
                        buf.writeDouble(p.spawnRange);
                    },
                    buf -> new SetSpawnerConfigPayload(
                            buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(),
                            buf.readVarInt(), buf.readDouble()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
