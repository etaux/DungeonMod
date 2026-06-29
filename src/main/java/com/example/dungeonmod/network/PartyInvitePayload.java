package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: invite a player to the sender's party by name (used by the invite GUI).
 */
public record PartyInvitePayload(String targetName) implements CustomPacketPayload {

    public static final Type<PartyInvitePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "party_invite"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PartyInvitePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeUtf(p.targetName),
                    buf -> new PartyInvitePayload(buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
