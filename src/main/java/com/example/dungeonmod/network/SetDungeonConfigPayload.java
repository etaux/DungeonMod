package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set per-dungeon configuration overrides (resolved from the core block).
 * Each value uses -1 to mean "use the server default".
 *
 * @param corePos       Dungeon Core position
 * @param cooldownHours auto-reset cooldown in hours (-1 = default, 0 = reset immediately when empty)
 * @param relock        relock chests on reset (-1 = default, 0 = off, 1 = on)
 * @param maxRunSeconds hard cap on run duration in seconds (-1 = default, 0 = no cap)
 * @param maxGroupSize  max players per party (-1 = default, 0 = unlimited)
 * @param instanced     true = copy the dungeon into the instances dimension per run
 */
public record SetDungeonConfigPayload(BlockPos corePos, int cooldownHours, int relock,
                                      int maxRunSeconds, int maxGroupSize, boolean instanced)
        implements CustomPacketPayload {

    public static final Type<SetDungeonConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "set_dungeon_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetDungeonConfigPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.corePos);
                        buf.writeInt(p.cooldownHours);
                        buf.writeInt(p.relock);
                        buf.writeInt(p.maxRunSeconds);
                        buf.writeInt(p.maxGroupSize);
                        buf.writeBoolean(p.instanced);
                    },
                    buf -> new SetDungeonConfigPayload(
                            buf.readBlockPos(), buf.readInt(), buf.readInt(), buf.readInt(),
                            buf.readInt(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
