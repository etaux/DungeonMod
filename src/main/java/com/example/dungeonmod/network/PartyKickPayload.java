package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C→S: party kick-vote actions.
 *
 * @param action 0 = start a vote (targetName + reason required), 1 = cast YES, 2 = cast NO
 * @param targetName the player to kick (for START)
 * @param reason     "afk" or "troll" (for START)
 */
public record PartyKickPayload(int action, String targetName, String reason) implements CustomPacketPayload {

    public static final int START = 0, YES = 1, NO = 2;

    public static final Type<PartyKickPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "party_kick"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PartyKickPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> { buf.writeVarInt(p.action); buf.writeUtf(p.targetName); buf.writeUtf(p.reason); },
                    buf -> new PartyKickPayload(buf.readVarInt(), buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
