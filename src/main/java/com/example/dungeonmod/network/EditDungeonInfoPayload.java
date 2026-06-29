package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set a dungeon's name and description (resolved from the core block at pos).
 *
 * @param corePos the Dungeon Core position whose dungeon is edited
 * @param name    new name
 * @param desc    new description
 */
public record EditDungeonInfoPayload(BlockPos corePos, String name, String desc) implements CustomPacketPayload {

    public static final Type<EditDungeonInfoPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "edit_dungeon_info"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EditDungeonInfoPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.corePos);
                        buf.writeUtf(p.name);
                        buf.writeUtf(p.desc);
                    },
                    buf -> new EditDungeonInfoPayload(buf.readBlockPos(), buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
