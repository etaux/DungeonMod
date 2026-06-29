package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: reward-chest preset actions (copy/paste templates).
 *
 * @param pos        the reward chest position
 * @param action     0 = save current chest as preset, 1 = load preset onto chest, 2 = delete preset
 * @param presetName the preset name
 */
public record ChestPresetPayload(BlockPos pos, int action, String presetName) implements CustomPacketPayload {

    public static final int SAVE = 0, LOAD = 1, DELETE = 2;

    public static final Type<ChestPresetPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "chest_preset"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChestPresetPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBlockPos(p.pos);
                        buf.writeVarInt(p.action);
                        buf.writeUtf(p.presetName);
                    },
                    buf -> new ChestPresetPayload(buf.readBlockPos(), buf.readVarInt(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
