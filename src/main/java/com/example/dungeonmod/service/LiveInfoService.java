package com.example.dungeonmod.service;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.network.CoreInfoSyncPayload;
import com.example.dungeonmod.region.Dungeon;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Periodically pushes live party/cooldown/status info to players who currently have
 * a DungeonMod Core or Config GUI open, so those screens update in real time.
 */
public final class LiveInfoService {
    private LiveInfoService() {}

    private static long last = 0;

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now - last < 10L) return; // ~ twice per second
        last = now;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            var menu = p.containerMenu;
            if (menu instanceof com.example.dungeonmod.menu.DungeonCoreMenu cm) {
                push(server, p, cm.getCorePos());
            } else if (menu instanceof com.example.dungeonmod.menu.DungeonConfigMenu dm) {
                push(server, p, dm.getPos());
            }
        }
    }

    private static void push(MinecraftServer server, ServerPlayer p, net.minecraft.core.BlockPos corePos) {
        String party = PartyManager.describe(server, p.getUUID());
        String cooldown = "";
        String status = "";
        if (corePos != null && p.level().getBlockEntity(corePos) instanceof DungeonCoreBlockEntity core
                && core.getDungeonId() != null) {
            Dungeon d = DungeonData.get(server).byId(core.getDungeonId());
            if (d != null) {
                status = DungeonService.statusText(d);
                // Cooldown resolved by the player's UUID (works even if they left the group).
                cooldown = com.example.dungeonmod.instance.ActiveInstanceManager.cooldownText(server, p.getUUID());
            }
        }
        PacketDistributor.sendToPlayer(p, new CoreInfoSyncPayload(party, cooldown, status));
    }
}
