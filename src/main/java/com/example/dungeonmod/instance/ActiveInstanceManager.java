package com.example.dungeonmod.instance;

import com.example.dungeonmod.config.DungeonConfig;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.Objective;
import com.example.dungeonmod.service.InstanceManager;
import com.example.dungeonmod.service.PartyManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Manages all live dungeon copies in the instances dimension: slot allocation,
 * launching (copy + teleport), per-position resolution (so copied chests/spawners
 * map to the right instance), tick (cooldown/pause/reset), and cleanup.
 *
 * <p>Runtime-only (not persisted): if the server restarts, in-flight instances are
 * abandoned and their slots cleared lazily. Templates and on-site runs are unaffected.
 */
public final class ActiveInstanceManager {
    private ActiveInstanceManager() {}

    private static final List<ActiveInstance> ACTIVE = new ArrayList<>();
    private static final BitSet USED_SLOTS = new BitSet();
    private static long lastCheck = 0;

    /* ---- slot allocation ---- */
    private static int allocateSlot() {
        int s = USED_SLOTS.nextClearBit(0);
        USED_SLOTS.set(s);
        return s;
    }
    private static void freeSlot(int slot) { USED_SLOTS.clear(slot); }

    /* ---- resolution ---- */
    @Nullable
    public static ActiveInstance instanceAt(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(InstanceDimension.LEVEL_KEY)) return null;
        for (ActiveInstance ai : ACTIVE) {
            if (ai.contains(pos)) return ai;
        }
        return null;
    }

    @Nullable
    public static ActiveInstance instanceOfParty(java.util.UUID reservationId) {
        for (ActiveInstance ai : ACTIVE) {
            if (ai.reservedBy.equals(reservationId)) return ai;
        }
        return null;
    }

    /**
     * Find the instance a player belongs to <b>by their UUID</b> (participant list),
     * regardless of their current party. This makes cooldown/pause robust even after
     * a player leaves or changes group.
     */
    @Nullable
    public static ActiveInstance instanceOfPlayer(java.util.UUID playerId) {
        for (ActiveInstance ai : ACTIVE) {
            if (ai.isParticipant(playerId)) return ai;
        }
        return null;
    }

    /**
     * Cooldown status text for the instance the player participates in (by UUID),
     * or "" if none / no cooldown pending. Shows "paused" when a participant is inside.
     */
    public static String cooldownText(MinecraftServer server, java.util.UUID playerId) {
        ActiveInstance ai = instanceOfPlayer(playerId);
        if (ai == null || ai.copying) return "";
        if (ai.cooldownRemainingTicks < 0) return "";
        String time = com.example.dungeonmod.service.InstanceManager
                .describeDuration(Math.max(0, ai.cooldownRemainingTicks));
        return ai.cooldownPaused
                ? "§b⏸ En pause §7(" + time + " restant)"
                : "§e⏳ Fermeture dans §f" + time;
    }

    public static List<ActiveInstance> all() { return ACTIVE; }

    /* ---- launch ---- */

    /**
     * Launch (or join) an instanced run for the player's party.
     * @return a user-facing message.
     */
    public static String launch(ServerPlayer player, Dungeon template) {
        MinecraftServer server = player.getServer();
        java.util.UUID group = PartyManager.reservationIdFor(player.getUUID());
        var party = PartyManager.partyOf(player.getUUID());
        boolean inParty = party != null;

        // Already a participant of a live instance (by UUID) → just re-enter it,
        // even if the player has since left/changed group (re-entry must not be lost).
        ActiveInstance existing = instanceOfPlayer(player.getUUID());
        if (existing == null) existing = instanceOfParty(group);
        if (existing != null && existing.templateDungeonId.equals(template.id())) {
            existing.addParticipant(player.getUUID()); // ensure they're tracked
            teleportToEntrance(server, existing, List.of(player), player);
            return "§a[Donjon] Vous rejoignez votre instance de « " + template.name() + " ».";
        }

        // Enforce max group size.
        int maxGroup = InstanceManager.effectiveMaxGroupSize(template);
        if (inParty && maxGroup > 0 && party.size() > maxGroup) {
            return "§c[Donjon] Votre groupe (" + party.size() + ") dépasse la limite de "
                    + maxGroup + " joueurs.";
        }

        ServerLevel srcLevel = server.getLevel(template.dimension());
        ServerLevel dstLevel = InstanceDimension.level(server);
        if (srcLevel == null) return "§c[Donjon] Dimension source du donjon introuvable.";
        if (dstLevel == null) return "§c[Donjon] Dimension d'instances non chargée.";

        int slot = allocateSlot();
        BlockPos dstMin = InstanceGrid.originForSlot(slot);
        ActiveInstance ai = new ActiveInstance(template, group, slot, dstMin);
        ACTIVE.add(ai);

        // Force-load the instance's chunks so the copy can write and BEs/spawners keep ticking.
        forceChunks(dstLevel, ai, true);

        // Record participants now (so they can pause the cooldown later).
        if (inParty) { for (java.util.UUID m : party.members()) ai.addParticipant(m); }
        else ai.addParticipant(player.getUUID());

        // Build the copy job; teleport the group in once it finishes.
        CopyJob job = new CopyJob(srcLevel, template.min(), template.max(), dstLevel, dstMin);
        long total = job.totalBlocks();
        List<ServerPlayer> members = inParty ? listMembers(server, group) : List.of(player);
        job.onComplete = () -> {
            ai.copying = false;
            ai.runStartTick = server.overworld().getGameTime();
            // Activate spawners in the copy.
            setSpawnersActive(server, ai, true);
            teleportToEntrance(server, ai, members, player);
            for (ServerPlayer m : members) {
                m.sendSystemMessage(Component.literal("§a[Donjon] Instance prête : « "
                        + template.name() + " ». Objectif : " + objectiveSummary(ai)));
            }
        };
        InstanceCopyService.enqueue(job);

        String who = inParty ? "groupe" : "solo";
        return "§e[Donjon] Création de votre instance de « " + template.name() + " » (" + who
                + ", " + total + " blocs)… vous y serez téléporté.";
    }

    private static List<ServerPlayer> listMembers(MinecraftServer server, java.util.UUID group) {
        return PartyManager.onlineMembersOf(server, group);
    }

    private static void teleportToEntrance(MinecraftServer server, ActiveInstance ai,
                                           List<ServerPlayer> members, ServerPlayer fallback) {
        ServerLevel dst = InstanceDimension.level(server);
        if (dst == null) return;
        BlockPos e = ai.entrance != null ? ai.entrance
                : new BlockPos((ai.min.getX() + ai.max.getX()) / 2, ai.min.getY() + 1,
                               (ai.min.getZ() + ai.max.getZ()) / 2);
        List<ServerPlayer> tps = (members == null || members.isEmpty()) ? List.of(fallback) : members;
        for (ServerPlayer m : tps) {
            if (m != null) m.teleportTo(dst, e.getX() + 0.5, e.getY(), e.getZ() + 0.5, m.getYRot(), m.getXRot());
        }
    }

    /* ---- objective completion (called from the death event for instanced kills) ---- */
    public static void onObjectiveProgress(MinecraftServer server, ActiveInstance ai,
                                           String deadEntityId, ServerPlayer killer) {
        if (!ai.isParticipant(killer.getUUID())) {
            com.example.dungeonmod.DungeonMod.LOGGER.info(
                    "[DungeonMod] Kill ignoré (non-participant) : {}", killer.getGameProfile().getName());
            return;
        }
        boolean changed = false;
        for (Objective o : ai.objectives) {
            if (o.done()) continue;
            switch (o.type()) {
                case KILL_BOSS -> {
                    if (deadEntityId.equalsIgnoreCase(o.target())) { completeObjective(server, ai, o); changed = true; }
                }
                case KILL_COUNT -> {
                    if (deadEntityId.equalsIgnoreCase(o.target())) {
                        o.setProgress(o.progress() + 1);
                        changed = true;
                        if (o.progress() >= o.count()) completeObjective(server, ai, o);
                        else notifyInstance(server, ai, "§e[Donjon] « " + o.description() + " » : "
                                + o.progress() + "/" + o.count());
                    }
                }
                case MANUAL -> {}
            }
        }
        if (!changed) {
            com.example.dungeonmod.DungeonMod.LOGGER.info(
                    "[DungeonMod] Kill '{}' ne correspond à aucune cible d'objectif de l'instance.", deadEntityId);
        }
        if (changed && DungeonConfig.ANNOUNCE_OBJECTIVE_COMPLETE.get() && ai.allObjectivesDone()) {
            notifyInstance(server, ai, "§a[Donjon] Tous les objectifs accomplis ! Bloc de Sortie disponible.");
        }
    }

    private static void completeObjective(MinecraftServer server, ActiveInstance ai, Objective o) {
        o.setDone(true);
        if (DungeonConfig.ANNOUNCE_OBJECTIVE_COMPLETE.get()) {
            notifyInstance(server, ai, "§a[Donjon] Objectif accompli : « " + o.description()
                    + " » ! Coffres liés déverrouillés.");
        }
    }

    /** Is the chest (by its objectiveId) currently locked in this instance? */
    public static boolean isChestLocked(ActiveInstance ai, String objectiveId) {
        if (objectiveId != null && !objectiveId.isBlank()) {
            // Comma-separated → unlock only when ALL listed objectives are done.
            for (String raw : objectiveId.split(",")) {
                String id = raw.trim();
                if (id.isEmpty()) continue;
                Objective o = ai.objectiveById(id);
                if (o == null || !o.done()) return true;
            }
            return false;
        }
        for (Objective o : ai.objectives) if (o.done()) return false;
        return true;
    }

    /* ---- tick: cooldown / pause / reset ---- */
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now - lastCheck < 40L) return;
        long since = lastCheck <= 0 ? 1L : (now - lastCheck);
        lastCheck = now;

        ServerLevel dst = InstanceDimension.level(server);
        if (dst == null) return;

        java.util.Iterator<ActiveInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveInstance ai = it.next();
            if (ai.copying) continue;

            // Any participant inside?
            boolean inside = false;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (ai.isParticipant(p.getUUID())
                        && p.level().dimension().equals(InstanceDimension.LEVEL_KEY)
                        && ai.contains(p.blockPosition())) { inside = true; break; }
            }

            long cd = cooldownTicks(ai.templateDungeonId, server);

            if (inside) {
                if (ai.cooldownRemainingTicks >= 0 && !ai.cooldownPaused) {
                    ai.cooldownPaused = true;
                    notifyInstance(server, ai, "§b[Donjon] Vous êtes revenu : cooldown EN PAUSE ("
                            + InstanceManager.describeDuration(Math.max(0, ai.cooldownRemainingTicks))
                            + " restant) tant que vous êtes à l'intérieur.");
                }
            } else {
                ai.cooldownPaused = false;
                if (ai.cooldownRemainingTicks < 0) {
                    ai.cooldownRemainingTicks = Math.max(0L, cd);
                    if (cd > 0) notifyInstance(server, ai, "§e[Donjon] Dernier membre sorti. "
                            + "Fermeture de l'instance dans " + InstanceManager.describeDuration(cd) + ".");
                } else {
                    ai.cooldownRemainingTicks -= since;
                }
                if (ai.cooldownRemainingTicks <= 0) {
                    close(server, ai);
                    it.remove();
                    continue;
                }
            }

            // Hard cap on run duration.
            long maxRun = InstanceManager.effectiveMaxRunSeconds(templateById(server, ai)) * 20L;
            if (maxRun > 0 && ai.runStartTick >= 0 && (now - ai.runStartTick) > maxRun) {
                notifyInstance(server, ai, "§e[Donjon] Temps maximal écoulé : instance fermée.");
                close(server, ai);
                it.remove();
            }
        }
    }

    private static long cooldownTicks(java.util.UUID templateId, MinecraftServer server) {
        Dungeon t = DungeonData.get(server).byId(templateId);
        int hours = (t != null) ? InstanceManager.effectiveCooldownHours(t)
                                : DungeonConfig.AUTO_RESET_COOLDOWN_HOURS.get();
        if (hours <= 0) return 0L;
        return hours * 3600L * 20L;
    }

    @Nullable
    private static Dungeon templateById(MinecraftServer server, ActiveInstance ai) {
        return DungeonData.get(server).byId(ai.templateDungeonId);
    }

    /** Close an instance: stop spawners, clear the slot to air, unforce chunks, free the slot. */
    public static void close(MinecraftServer server, ActiveInstance ai) {
        ServerLevel dst = InstanceDimension.level(server);
        setSpawnersActive(server, ai, false);
        if (dst != null) {
            InstanceCopyService.clearBox(dst, ai.min, ai.max);
            forceChunks(dst, ai, false);
        }
        freeSlot(ai.slot);
    }

    /** Force-load (or release) all chunks spanning the instance box. */
    private static void forceChunks(ServerLevel level, ActiveInstance ai, boolean forced) {
        int cx0 = ai.min.getX() >> 4, cx1 = ai.max.getX() >> 4;
        int cz0 = ai.min.getZ() >> 4, cz1 = ai.max.getZ() >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                level.setChunkForced(cx, cz, forced);
            }
        }
    }

    private static void setSpawnersActive(MinecraftServer server, ActiveInstance ai, boolean active) {
        ServerLevel dst = InstanceDimension.level(server);
        if (dst == null) return;
        for (BlockPos pos : ai.spawners) {
            if (dst.getBlockEntity(pos)
                    instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity be) {
                if (active) be.startWaves(); else be.stopWaves();
            }
        }
    }

    private static void notifyInstance(MinecraftServer server, ActiveInstance ai, String msg) {
        // Notify every online participant by UUID (covers players who left the group).
        for (java.util.UUID id : ai.participants) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) p.sendSystemMessage(Component.literal(msg));
        }
    }

    /* ---- robustness (E4) ---- */

    /**
     * Called on server start. Runtime instances don't survive a restart, so we drop
     * any stale state and rescue any player still standing in the instances dimension
     * (their instance no longer exists) by sending them to the overworld spawn.
     */
    public static void onServerStarted(MinecraftServer server) {
        ACTIVE.clear();
        USED_SLOTS.clear();
        InstanceCopyService.cancelAll();
        rescueStrandedPlayers(server);
    }

    /** Send any player currently inside the instances dimension back to the overworld spawn. */
    public static void rescueStrandedPlayers(MinecraftServer server) {
        ServerLevel ow = server.overworld();
        BlockPos s = ow.getSharedSpawnPos();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension().equals(InstanceDimension.LEVEL_KEY)
                    && instanceAt((ServerLevel) p.level(), p.blockPosition()) == null) {
                p.teleportTo(ow, s.getX() + 0.5, s.getY() + 1.0, s.getZ() + 0.5, p.getYRot(), p.getXRot());
                p.sendSystemMessage(Component.literal(
                        "§e[Donjon] Votre instance n'existe plus, vous avez été ramené au spawn."));
            }
        }
    }

    /**
     * Called when a player logs in. If they reconnect inside the instances dimension
     * but their instance is gone, send them to the overworld spawn.
     */
    public static void onPlayerLogin(ServerPlayer player) {
        if (!player.level().dimension().equals(InstanceDimension.LEVEL_KEY)) return;
        ServerLevel lvl = (ServerLevel) player.level();
        if (instanceAt(lvl, player.blockPosition()) == null) {
            ServerLevel ow = player.getServer().overworld();
            BlockPos s = ow.getSharedSpawnPos();
            player.teleportTo(ow, s.getX() + 0.5, s.getY() + 1.0, s.getZ() + 0.5,
                    player.getYRot(), player.getXRot());
            player.sendSystemMessage(Component.literal(
                    "§e[Donjon] Votre instance n'existe plus, vous avez été ramené au spawn."));
        }
    }

    /** Admin: force-close every active instance now (clears all slots). */
    public static int closeAll(MinecraftServer server) {
        int n = ACTIVE.size();
        for (ActiveInstance ai : new ArrayList<>(ACTIVE)) {
            close(server, ai);
        }
        ACTIVE.clear();
        return n;
    }

    /** When a template is deleted, close any of its live instances. */
    public static void onTemplateDeleted(MinecraftServer server, java.util.UUID templateId) {
        java.util.Iterator<ActiveInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveInstance ai = it.next();
            if (ai.templateDungeonId.equals(templateId)) {
                notifyInstance(server, ai, "§c[Donjon] Le donjon a été supprimé : instance fermée.");
                rescueParticipants(server, ai);
                close(server, ai);
                it.remove();
            }
        }
    }

    /** Teleport any participant still inside the instance back to the overworld spawn. */
    private static void rescueParticipants(MinecraftServer server, ActiveInstance ai) {
        ServerLevel ow = server.overworld();
        BlockPos sp = ow.getSharedSpawnPos();
        for (java.util.UUID id : ai.participants) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && p.level().dimension().equals(InstanceDimension.LEVEL_KEY)
                    && ai.contains(p.blockPosition())) {
                AdventureModeService.restoreNow(p);
                p.teleportTo(ow, sp.getX() + 0.5, sp.getY() + 1.0, sp.getZ() + 0.5, p.getYRot(), p.getXRot());
            }
        }
    }

    /**
     * Admin: reset (close) all live instances of a dungeon template.
     * @return the number of instances closed.
     */
    public static int resetTemplateInstances(MinecraftServer server, java.util.UUID templateId) {
        int n = 0;
        java.util.Iterator<ActiveInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveInstance ai = it.next();
            if (ai.templateDungeonId.equals(templateId)) {
                notifyInstance(server, ai, "§e[Donjon] Votre instance a été réinitialisée par un admin.");
                rescueParticipants(server, ai);
                close(server, ai);
                it.remove();
                n++;
            }
        }
        return n;
    }

    /**
     * Admin: reset (close) the live instance a given player participates in (by UUID).
     * @return true if an instance was closed.
     */
    public static boolean resetPlayerInstance(MinecraftServer server, java.util.UUID playerId) {
        ActiveInstance ai = instanceOfPlayer(playerId);
        if (ai == null) return false;
        notifyInstance(server, ai, "§e[Donjon] Votre instance a été réinitialisée par un admin.");
        rescueParticipants(server, ai);
        close(server, ai);
        ACTIVE.remove(ai);
        return true;
    }

    private static String objectiveSummary(ActiveInstance ai) {
        int total = ai.objectives.size();
        if (total == 0) return "aucun";
        if (total == 1) return ai.objectives.get(0).summary();
        int done = 0; for (Objective o : ai.objectives) if (o.done()) done++;
        return total + " objectifs (" + done + " accompli" + (done > 1 ? "s" : "") + ")";
    }
}
