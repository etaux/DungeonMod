package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S→C: live info refresh for open DungeonMod GUIs (party + cooldown text).
 * Pushed periodically by the server so screens update in real time.
 */
public record CoreInfoSyncPayload(String partyText, String cooldownText, String statusText)
        implements CustomPacketPayload {

    public static final Type<CoreInfoSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DungeonMod.MODID, "core_info_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CoreInfoSyncPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUtf(p.partyText);
                        buf.writeUtf(p.cooldownText);
                        buf.writeUtf(p.statusText);
                    },
                    buf -> new CoreInfoSyncPayload(buf.readUtf(), buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
