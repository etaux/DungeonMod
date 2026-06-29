package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: bind a reward chest to a dungeon objective by its free-text id.
 * An empty id means "no specific objective" (unlock when any objective is done).
 *
 * @param pos         the reward chest position
 * @param objectiveId the free-text objective id
 */
public record SetChestObjectivePayload(BlockPos pos, String objectiveId) implements CustomPacketPayload {

    public static final Type<SetChestObjectivePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "set_chest_objective"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetChestObjectivePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeUtf(p.objectiveId);
                    },
                    buf -> new SetChestObjectivePayload(buf.readBlockPos(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
