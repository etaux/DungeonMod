package com.example.dungeonmod.service;

import com.example.dungeonmod.config.DungeonConfig;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Manages dungeon "runs": reserving a pre-built area for a group, tracking
 * timeouts/limits, and resetting (which re-locks reward chests).
 */
public final class InstanceManager {
    private InstanceManager() {}

    private static long lastCheck = 0;

    /** Start (or join) a run for the player's party (solo = a one-person party). */
    public static String startRun(ServerPlayer player, Dungeon d) {
        MinecraftServer server = player.getServer();
        UUID group = PartyManager.reservationIdFor(player.getUUID());
        long now = player.serverLevel().getGameTime();

        var party = PartyManager.partyOf(player.getUUID());
        boolean inParty = party != null;

        if (d.isReserved() && !group.equals(d.reservedBy())) {
            return "§c[Donjon] « " + d.name() + " » est déjà occupé par un autre groupe.";
        }

        // Enforce the max group size (only meaningful for a fresh run by a real party).
        int maxGroup = effectiveMaxGroupSize(d);
        if (inParty && maxGroup > 0 && party.size() > maxGroup) {
            return "§c[Donjon] Votre groupe (" + party.size() + ") dépasse la limite de "
                    + maxGroup + " joueurs pour « " + d.name() + " ».";
        }

        boolean freshRun = !d.isReserved();
        if (freshRun) {
            d.resetRun();
            d.setReservedBy(group);
            d.setRunStartTick(now);
            // Lock reward chests at the start of a fresh run.
            RewardLock.lockAll(server, d);
            // Start linked spawners.
            setSpawnersActive(server, d, true);
        }
        // Record participants (so they can pause the cooldown by returning later).
        if (inParty) {
            for (UUID m : party.members()) d.addParticipant(m);
        } else {
            d.addParticipant(player.getUUID());
        }
        d.setLastSeenTick(now);
        DungeonData.get(server).markDirty();

        // Teleport everyone who started this run.
        if (d.entrance() != null) {
            ServerLevel level = server.getLevel(d.dimension());
            if (level != null) {
                BlockPos e = d.entrance();
                if (freshRun && inParty) {
                    // Whole party enters together on a fresh run.
                    for (ServerPlayer m : PartyManager.onlineMembersOf(server, group)) {
                        m.teleportTo(level, e.getX() + 0.5, e.getY(), e.getZ() + 0.5, m.getYRot(), m.getXRot());
                    }
                } else {
                    // Joining an ongoing run (or solo) → just this player.
                    player.teleportTo(level, e.getX() + 0.5, e.getY(), e.getZ() + 0.5, player.getYRot(), player.getXRot());
                }
            }
        }
        String who = inParty ? "groupe (" + PartyManager.describe(server, player.getUUID()) + "§r)" : "solo";
        return "§a[Donjon] Run lancé dans « " + d.name() + " » en " + who
                + ". Objectif : " + DungeonService.objectiveText(d);
    }

    /** Reset a run: release reservation, clear progress, re-lock chests, clear claims. */
    public static void resetRun(MinecraftServer server, Dungeon d) {
        d.resetRun();
        if (effectiveRelock(d)) {
            RewardLock.lockAll(server, d);
        }
        clearChestClaims(server, d);
        setSpawnersActive(server, d, false);
        d.setLastResetTick(server.overworld().getGameTime());
        DungeonData.get(server).markDirty();
    }

    /** Start or stop all linked spawners of a dungeon. */
    private static void setSpawnersActive(MinecraftServer server, Dungeon d, boolean active) {
        ServerLevel level = server.getLevel(d.dimension());
        if (level == null) return;
        for (BlockPos pos : d.spawners()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos)
                    instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity be) {
                if (active) be.startWaves(); else be.stopWaves();
            }
        }
    }

    /** Effective auto-reset cooldown (in game ticks) for a dungeon, or 0 if disabled. */
    private static long cooldownTicks(Dungeon d) {
        int hours = effectiveCooldownHours(d);
        if (hours <= 0) return 0L;
        return hours * 3600L * 20L; // hours → seconds → ticks
    }

    public static int effectiveCooldownHours(Dungeon d) {
        return d.resetCooldownHours() >= 0
                ? d.resetCooldownHours()
                : DungeonConfig.AUTO_RESET_COOLDOWN_HOURS.get();
    }

    public static boolean effectiveRelock(Dungeon d) {
        return d.relockOnResetOverride() >= 0
                ? d.relockOnResetOverride() == 1
                : DungeonConfig.RELOCK_ON_RESET.get();
    }

    public static int effectiveMaxRunSeconds(Dungeon d) {
        return d.maxRunSecondsOverride() >= 0
                ? d.maxRunSecondsOverride()
                : DungeonConfig.MAX_RUN_SECONDS.get();
    }

    public static int effectiveMaxGroupSize(Dungeon d) {
        return d.maxGroupSizeOverride() >= 0
                ? d.maxGroupSizeOverride()
                : DungeonConfig.MAX_GROUP_SIZE.get();
    }

    /** Clear every player's rolled loot on all reward chests of the dungeon. */
    private static void clearChestClaims(MinecraftServer server, Dungeon d) {
        ServerLevel level = server.getLevel(d.dimension());
        if (level == null) return;
        for (BlockPos pos : d.rewardChests()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos)
                    instanceof com.example.dungeonmod.blockentity.RewardChestBlockEntity be) {
                be.clearLoot();
            }
        }
    }

    /** Called every server tick (throttled). Handles timeouts and run limits. */
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now - lastCheck < 40L) return; // ~ every 2 seconds
        long lastTickGameTime = lastCheck <= 0 ? now : lastCheck; // ticks since previous run
        lastCheck = now;

        DungeonData data = DungeonData.get(server);
        for (Dungeon d : data.all()) {
            if (!d.isReserved()) continue;

            ServerLevel level = server.getLevel(d.dimension());
            if (level == null) continue;

            // Is any PARTICIPANT (by UUID — current members + ever-joined) inside the box?
            // Participants can pause the cooldown by returning even if they left the party.
            boolean participantInside = false;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (d.isParticipant(p.getUUID())
                        && p.level().dimension().equals(d.dimension())
                        && d.contains(d.dimension(), p.blockPosition())) {
                    participantInside = true;
                    break;
                }
            }

            long cd = cooldownTicks(d);
            long sinceCheck = Math.max(1L, now - lastTickGameTime); // ticks elapsed since last run

            if (participantInside) {
                // Someone is inside → keep run alive. If a cooldown was running, FREEZE it
                // (keep the remaining time as-is, don't decrement, don't cancel).
                d.setLastSeenTick(now);
                // If a cooldown was pending and we weren't already paused → announce the pause once.
                if (d.cooldownRemainingTicks() >= 0 && !d.cooldownPaused()) {
                    d.setCooldownPaused(true);
                    notifyGroup(server, d, "§b[Donjon] Vous êtes revenu dans « " + d.name()
                            + " » : le cooldown est §lEN PAUSE§r§b ("
                            + describeDuration(Math.max(0, d.cooldownRemainingTicks()))
                            + " restant) tant que vous restez à l'intérieur.");
                }
            } else {
                // Nobody inside → the pause (if any) is lifted; the countdown resumes.
                d.setCooldownPaused(false);
                // Empty → start the cooldown if not pending yet, else decrement (pause = frozen above).
                if (d.cooldownRemainingTicks() < 0) {
                    d.setCooldownRemainingTicks(Math.max(0L, cd));
                    data.markDirty();
                    if (cd > 0) {
                        notifyGroup(server, d, "§e[Donjon] Dernier membre sorti de « " + d.name()
                                + " ». Réinitialisation dans " + describeDuration(cd) + ".");
                    }
                } else {
                    d.setCooldownRemainingTicks(d.cooldownRemainingTicks() - sinceCheck);
                }
                if (d.cooldownRemainingTicks() <= 0) {
                    notifyGroup(server, d, "§e[Donjon] « " + d.name() + " » a été réinitialisé.");
                    resetRun(server, d);
                    continue;
                }
            }

            // Hard cap: maximum run duration regardless of presence.
            long maxRun = effectiveMaxRunSeconds(d) * 20L;
            boolean overTime = maxRun > 0 && d.runStartTick() >= 0 && (now - d.runStartTick()) > maxRun;
            if (overTime) {
                notifyGroup(server, d, "§e[Donjon] Temps maximal écoulé : « " + d.name() + " » réinitialisé.");
                resetRun(server, d);
            }
        }
    }

    /** Human-readable duration from ticks (e.g. "24h", "5min", "30s"). */
    public static String describeDuration(long ticks) {
        long seconds = ticks / 20L;
        if (seconds >= 3600) {
            long h = seconds / 3600; long m = (seconds % 3600) / 60;
            return m > 0 ? (h + "h" + m + "min") : (h + "h");
        }
        if (seconds >= 60) return (seconds / 60) + "min";
        return seconds + "s";
    }

    private static void notifyGroup(MinecraftServer server, Dungeon d, String msg) {
        if (d.reservedBy() == null) return;
        for (ServerPlayer p : PartyManager.onlineMembersOf(server, d.reservedBy())) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }
}
