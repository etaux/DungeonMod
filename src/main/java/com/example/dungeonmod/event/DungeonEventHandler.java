package com.example.dungeonmod.event;

import com.example.dungeonmod.config.DungeonConfig;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import java.util.UUID;
import com.example.dungeonmod.region.Objective;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Tracks dungeon objectives. Objectives are <b>independent</b>: a mob death is
 * checked against every not-yet-done objective of the dungeon the death happened
 * in, and completing one unlocks only the chests bound to its id.
 */
public class DungeonEventHandler {

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        Level level = dead.level();
        if (level.isClientSide()) return;
        MinecraftServer server = level.getServer();
        if (server == null) return;

        // Instanced dungeons: resolve the live instance in the instances dimension.
        if (level.dimension().equals(com.example.dungeonmod.instance.InstanceDimension.LEVEL_KEY)
                && level instanceof net.minecraft.server.level.ServerLevel sl) {
            // Prefer the killer's instance (player is reliably inside); fall back to the
            // dead mob's position (covers mobs killed by traps without a player kill).
            com.example.dungeonmod.instance.ActiveInstance ai = null;
            net.minecraft.server.level.ServerPlayer killer =
                    (event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer p) ? p : null;
            if (killer != null) {
                ai = com.example.dungeonmod.instance.ActiveInstanceManager.instanceOfPlayer(killer.getUUID());
                // Make sure the killer is actually in that instance's box right now.
                if (ai != null && !ai.contains(killer.blockPosition())) {
                    ai = com.example.dungeonmod.instance.ActiveInstanceManager.instanceAt(sl, killer.blockPosition());
                }
            }
            if (ai == null) {
                ai = com.example.dungeonmod.instance.ActiveInstanceManager.instanceAt(sl, dead.blockPosition());
            }
            if (ai != null && killer != null) {
                com.example.dungeonmod.instance.ActiveInstanceManager.onObjectiveProgress(
                        server, ai, entityId(dead), killer);
            }
            return;
        }

        Dungeon d = DungeonData.get(server).at(level.dimension(), dead.blockPosition());
        if (d == null || !d.isReserved()) return;

        // Only count kills credited to a player of the reserving party.
        if (!(event.getSource().getEntity() instanceof Player killer)) return;
        UUID reservedBy = d.reservedBy();
        if (reservedBy != null) {
            boolean isMember = com.example.dungeonmod.service.PartyManager
                    .onlineMembersOf(server, reservedBy).stream()
                    .anyMatch(m -> m.getUUID().equals(killer.getUUID()));
            if (!isMember) return;
        }

        String deadId = entityId(dead);
        boolean changed = false;

        for (Objective o : d.objectives()) {
            if (o.done()) continue;
            switch (o.type()) {
                case KILL_BOSS -> {
                    if (deadId.equalsIgnoreCase(o.target())) {
                        complete(server, d, o);
                        changed = true;
                    }
                }
                case KILL_COUNT -> {
                    if (deadId.equalsIgnoreCase(o.target())) {
                        o.setProgress(o.progress() + 1);
                        changed = true;
                        if (o.progress() >= o.count()) {
                            complete(server, d, o);
                        } else {
                            notify(server, d, "§e[Donjon] « " + o.description() + " » : "
                                    + o.progress() + "/" + o.count());
                        }
                    }
                }
                case MANUAL -> { /* completed via admin action only */ }
            }
        }
        if (changed) DungeonData.get(server).markDirty();
    }

    private void complete(MinecraftServer server, Dungeon d, Objective o) {
        o.setDone(true);
        if (DungeonConfig.ANNOUNCE_OBJECTIVE_COMPLETE.get()) {
            notify(server, d, "§a[Donjon] Objectif accompli : « " + o.description()
                    + " » ! Les coffres liés sont déverrouillés.");
        }
        if (d.allObjectivesDone()) {
            notify(server, d, "§a[Donjon] Tous les objectifs de « " + d.name()
                    + " » sont accomplis ! Vous pouvez utiliser le bloc de Sortie.");
        }
    }

    private void notify(MinecraftServer server, Dungeon d, String msg) {
        if (d.reservedBy() == null) return;
        for (ServerPlayer p : com.example.dungeonmod.service.PartyManager
                .onlineMembersOf(server, d.reservedBy())) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }

    /* ---- Party cleanup on logout ---- */
    @SubscribeEvent
    public void onPlayerLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        com.example.dungeonmod.service.PartyManager.onLogout(event.getEntity().getUUID());
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            com.example.dungeonmod.instance.AdventureModeService.onLogout(sp);
        }
    }

    /* ---- Rescue players who reconnect inside a dead instance ---- */
    @SubscribeEvent
    public void onPlayerLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            com.example.dungeonmod.instance.ActiveInstanceManager.onPlayerLogin(sp);
        }
    }

    private static String entityId(LivingEntity e) {
        ResourceLocation rl = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return rl == null ? "" : rl.toString();
    }
}
