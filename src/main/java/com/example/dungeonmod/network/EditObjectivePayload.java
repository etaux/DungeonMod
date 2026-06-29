package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: add / update / delete a dungeon objective (resolved from the core at pos).
 *
 * @param corePos    the Dungeon Core position
 * @param action     0 = add, 1 = update (by id), 2 = delete (by id)
 * @param id         objective id (key)
 * @param desc       free-text description (add/update)
 * @param objType    "KILL_BOSS" | "KILL_COUNT" | "MANUAL" (add/update)
 * @param target     entity id for kill objectives (add/update)
 * @param count      kill count for KILL_COUNT (add/update)
 */
public record EditObjectivePayload(BlockPos corePos, int action, String id, String desc,
                                   String objType, String target, int count)
        implements CustomPacketPayload {

    public static final int ADD = 0, UPDATE = 1, DELETE = 2;

    public static final Type<EditObjectivePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "edit_objective"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EditObjectivePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.corePos);
                        buf.writeVarInt(p.action);
                        buf.writeUtf(p.id);
                        buf.writeUtf(p.desc);
                        buf.writeUtf(p.objType);
                        buf.writeUtf(p.target);
                        buf.writeVarInt(p.count);
                    },
                    buf -> new EditObjectivePayload(
                            buf.readBlockPos(), buf.readVarInt(), buf.readUtf(), buf.readUtf(),
                            buf.readUtf(), buf.readUtf(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
