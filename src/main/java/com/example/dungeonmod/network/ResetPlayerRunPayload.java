package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S (admin only): reset the dungeon instance of the named player.
 */
public record ResetPlayerRunPayload(String targetName) implements CustomPacketPayload {

    public static final Type<ResetPlayerRunPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "reset_player_run"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ResetPlayerRunPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeUtf(p.targetName),
                    buf -> new ResetPlayerRunPayload(buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
