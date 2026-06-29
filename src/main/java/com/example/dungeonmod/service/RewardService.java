package com.example.dungeonmod.service;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.Objective;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Lock check for reward chests (loot is handled by the per-player loot menu). */
public final class RewardService {
    private RewardService() {}

    /**
     * @return null if the player may open the chest, otherwise a French denial message.
     */
    @org.jetbrains.annotations.Nullable
    public static String checkLock(Player playerRaw, RewardChestBlockEntity be) {
        if (!(playerRaw instanceof ServerPlayer player)) return "";
        if (!be.isLockedByObjective()) return null; // not locked → always open

        // If this chest is inside a live instance, use that instance's objective state.
        if (player.level().dimension().equals(com.example.dungeonmod.instance.InstanceDimension.LEVEL_KEY)
                && player.level() instanceof ServerLevel sl) {
            var ai = com.example.dungeonmod.instance.ActiveInstanceManager.instanceAt(sl, be.getBlockPos());
            if (ai != null) {
                boolean locked = com.example.dungeonmod.instance.ActiveInstanceManager
                        .isChestLocked(ai, be.getObjectiveId());
                if (locked) {
                    // Diagnostic: list which objective ids exist vs what the chest is linked to.
                    StringBuilder objs = new StringBuilder();
                    for (var o : ai.objectives) objs.append(o.id()).append(o.done() ? "(✔) " : "(✗) ");
                    com.example.dungeonmod.DungeonMod.LOGGER.info(
                            "[DungeonMod] Coffre verrouillé. lié à '{}' ; objectifs instance : {}",
                            be.getObjectiveId(), objs.toString().trim());
                    return "§c[Donjon] Coffre verrouillé : accomplissez l'objectif d'abord !";
                }
                return null;
            }
        }

        Dungeon d = resolveDungeon(player, be);
        if (d == null) {
            return "§c[Donjon] Ce coffre est verrouillé (aucun donjon lié).";
        }
        if (RewardLock.isChestLocked(d, be)) {
            String objId = be.getObjectiveId();
            Objective o = (objId == null || objId.isBlank()) ? null : d.objectiveById(objId);
            if (o != null) {
                return "§c[Donjon] Coffre verrouillé : accomplissez « " + o.description() + " » d'abord !";
            }
            return "§c[Donjon] Coffre verrouillé : accomplissez l'objectif d'abord !";
        }
        return null;
    }

    @org.jetbrains.annotations.Nullable
    private static Dungeon resolveDungeon(ServerPlayer player, RewardChestBlockEntity be) {
        DungeonData data = DungeonData.get(player.getServer());
        if (be.getDungeonId() != null) {
            Dungeon d = data.byId(be.getDungeonId());
            if (d != null) return d;
        }
        return data.at(player.level().dimension(), be.getBlockPos());
    }
}
