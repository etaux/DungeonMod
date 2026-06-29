package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: set whether a reward chest is locked by the dungeon objective.
 */
public record ToggleChestLockPayload(BlockPos pos, boolean locked) implements CustomPacketPayload {

    public static final Type<ToggleChestLockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "toggle_chest_lock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleChestLockPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeBoolean(p.locked);
                    },
                    buf -> new ToggleChestLockPayload(buf.readBlockPos(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
