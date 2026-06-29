package com.example.dungeonmod.service;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.Objective;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Reward-chest locking, now <b>per objective</b>.
 *
 * <p>Each reward chest stores an {@code objectiveId} pointing at one of the
 * dungeon's objectives. A chest is LOCKED while that objective is not done.
 * Locking/unlocking is therefore derived from the objectives' run state; this
 * class only resets that state at the start of a run and is a hook for future
 * effects (particles / sounds).
 */
public final class RewardLock {
    private RewardLock() {}

    /** At the start of a fresh run, mark every objective as not-done (locks all chests). */
    public static void lockAll(MinecraftServer server, Dungeon d) {
        for (Objective o : d.objectives()) o.setDone(false);
    }

    /** Mark a single objective as done (unlocks the chests bound to it). */
    public static void completeObjective(MinecraftServer server, Dungeon d, Objective o) {
        o.setDone(true);
    }

    /**
     * Is the given chest currently locked?
     * The chest's objectiveId selects which objective gates it. If blank or unknown,
     * we fall back to "unlocked once ANY objective is done" so old setups still work.
     */
    public static boolean isChestLocked(Dungeon d, RewardChestBlockEntity be) {
        if (!be.isLockedByObjective()) return false;
        java.util.List<String> ids = be.objectiveIds();
        if (!ids.isEmpty()) {
            // Multiple objectives → unlock only when ALL listed objectives are done.
            for (String id : ids) {
                Objective o = d.objectiveById(id);
                if (o == null || !o.done()) return true; // unknown or unfinished → locked
            }
            return false;
        }
        // No explicit link: unlock as soon as any objective is completed.
        for (Objective o : d.objectives()) if (o.done()) return false;
        return true;
    }

    /** Convenience for code that only has the server + dungeon + position. */
    public static boolean isChestLockedAt(MinecraftServer server, Dungeon d, BlockPos pos) {
        ServerLevel level = server.getLevel(d.dimension());
        if (level == null) return true;
        if (level.getBlockEntity(pos) instanceof RewardChestBlockEntity be) {
            return isChestLocked(d, be);
        }
        return true;
    }
}
