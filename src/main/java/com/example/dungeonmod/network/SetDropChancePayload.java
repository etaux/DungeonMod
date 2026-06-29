package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set the drop chance (%) of a reward-chest template slot.
 *
 * @param pos    the reward chest position
 * @param slot   template slot index (0..26)
 * @param chance percentage 0..100 (supports decimals)
 */
public record SetDropChancePayload(BlockPos pos, int slot, double chance) implements CustomPacketPayload {

    public static final Type<SetDropChancePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "set_drop_chance"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetDropChancePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeVarInt(p.slot);
                        buf.writeDouble(p.chance);
                    },
                    buf -> new SetDropChancePayload(buf.readBlockPos(), buf.readVarInt(), buf.readDouble()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
