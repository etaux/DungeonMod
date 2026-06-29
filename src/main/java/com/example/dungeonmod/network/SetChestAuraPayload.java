package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set a reward chest's aura type (0 = none, 1 = silver, 2 = gold).
 */
public record SetChestAuraPayload(BlockPos pos, int aura) implements CustomPacketPayload {

    public static final Type<SetChestAuraPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "set_chest_aura"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetChestAuraPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> { buf.writeBlockPos(p.pos); buf.writeVarInt(p.aura); },
                    buf -> new SetChestAuraPayload(buf.readBlockPos(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
