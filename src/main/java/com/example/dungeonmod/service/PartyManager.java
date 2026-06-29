package com.example.dungeonmod.service;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * In-memory management of player parties and pending invitations.
 *
 * <p>Design notes:
 * <ul>
 *   <li>A player belongs to at most one party at a time ({@link #partyOf}).</li>
 *   <li>The party id used for dungeon reservation is {@link #reservationIdFor}:
 *       the party's id if in a party, otherwise the player's own UUID (solo).</li>
 *   <li>Invitations are simple leader→target offers, accepted with a button/command.</li>
 * </ul>
 */
public final class PartyManager {
    private PartyManager() {}

    private static final Map<UUID, Party> PARTIES = new HashMap<>();      // partyId → party
    private static final Map<UUID, UUID> PLAYER_PARTY = new HashMap<>();  // player → partyId
    private static final Map<UUID, UUID> INVITES = new HashMap<>();       // target → partyId

    /* ---- lookups ---- */
    @Nullable
    public static Party partyOf(UUID player) {
        UUID pid = PLAYER_PARTY.get(player);
        return pid == null ? null : PARTIES.get(pid);
    }

    /** The id a dungeon should reserve for this player (party id, or own UUID if solo). */
    public static UUID reservationIdFor(UUID player) {
        Party p = partyOf(player);
        return p != null ? p.id() : player;
    }

    /** All online members for a reservation id (party members, or just the solo player). */
    public static List<ServerPlayer> onlineMembersOf(MinecraftServer server, UUID reservationId) {
        List<ServerPlayer> out = new ArrayList<>();
        Party party = PARTIES.get(reservationId);
        if (party != null) {
            for (UUID m : party.members()) {
                ServerPlayer sp = server.getPlayerList().getPlayer(m);
                if (sp != null) out.add(sp);
            }
        } else {
            ServerPlayer sp = server.getPlayerList().getPlayer(reservationId);
            if (sp != null) out.add(sp);
        }
        return out;
    }

    /* ---- party lifecycle ---- */

    /** Create a party led by the player (if not already in one). Returns a status message. */
    public static String createParty(ServerPlayer leader) {
        if (partyOf(leader.getUUID()) != null) {
            return "§e[Groupe] Vous êtes déjà dans un groupe. Quittez-le d'abord (/dungeon party leave).";
        }
        UUID pid = UUID.randomUUID();
        Party party = new Party(pid, leader.getUUID());
        PARTIES.put(pid, party);
        PLAYER_PARTY.put(leader.getUUID(), pid);
        return "§a[Groupe] Groupe créé ! Invitez des joueurs avec /dungeon party invite <joueur>.";
    }

    /** Leader invites a target player. */
    public static String invite(ServerPlayer leader, ServerPlayer target) {
        Party party = partyOf(leader.getUUID());
        if (party == null) {
            // Auto-create a party so inviting "just works".
            createParty(leader);
            party = partyOf(leader.getUUID());
        }
        if (party == null) return "§c[Groupe] Impossible de créer le groupe.";
        if (!party.leader().equals(leader.getUUID())) {
            return "§c[Groupe] Seul le chef du groupe peut inviter.";
        }
        if (party.isMember(target.getUUID())) {
            return "§e[Groupe] " + target.getGameProfile().getName() + " est déjà dans le groupe.";
        }
        if (partyOf(target.getUUID()) != null) {
            return "§e[Groupe] " + target.getGameProfile().getName() + " est déjà dans un autre groupe.";
        }
        INVITES.put(target.getUUID(), party.id());
        target.sendSystemMessage(Component.literal(
                "§a[Groupe] " + leader.getGameProfile().getName()
                + " vous invite ! Tapez §f/dungeon party accept §apour rejoindre."));
        return "§a[Groupe] Invitation envoyée à " + target.getGameProfile().getName() + ".";
    }

    /** Target accepts a pending invite. */
    public static String accept(ServerPlayer target) {
        UUID pid = INVITES.remove(target.getUUID());
        if (pid == null) return "§e[Groupe] Aucune invitation en attente.";
        Party party = PARTIES.get(pid);
        if (party == null) return "§c[Groupe] Ce groupe n'existe plus.";
        if (partyOf(target.getUUID()) != null) {
            return "§e[Groupe] Vous êtes déjà dans un groupe.";
        }
        // Global safety cap from server config (per-dungeon caps are enforced at run start).
        int globalMax = com.example.dungeonmod.config.DungeonConfig.MAX_GROUP_SIZE.get();
        if (globalMax > 0 && party.size() >= globalMax) {
            return "§c[Groupe] Le groupe a atteint la taille maximale (" + globalMax + ").";
        }
        party.add(target.getUUID());
        PLAYER_PARTY.put(target.getUUID(), pid);
        broadcast(target.getServer(), party,
                "§a[Groupe] " + target.getGameProfile().getName() + " a rejoint le groupe !");
        return "§a[Groupe] Vous avez rejoint le groupe.";
    }

    /** Player leaves their party (disbands it if the leader leaves). */
    public static String leave(ServerPlayer player) {
        Party party = partyOf(player.getUUID());
        if (party == null) return "§e[Groupe] Vous n'êtes dans aucun groupe.";
        MinecraftServer server = player.getServer();

        if (party.leader().equals(player.getUUID())) {
            // Leader leaving → disband.
            broadcast(server, party, "§e[Groupe] Le groupe a été dissous (le chef est parti).");
            for (UUID m : new ArrayList<>(party.members())) PLAYER_PARTY.remove(m);
            PARTIES.remove(party.id());
            return "§a[Groupe] Groupe dissous.";
        }
        party.remove(player.getUUID());
        PLAYER_PARTY.remove(player.getUUID());
        broadcast(server, party, "§e[Groupe] " + player.getGameProfile().getName() + " a quitté le groupe.");
        return "§a[Groupe] Vous avez quitté le groupe.";
    }

    /** Build a readable member list for display. */
    public static String describe(MinecraftServer server, UUID player) {
        Party party = partyOf(player);
        if (party == null) return "§7Solo";
        StringBuilder sb = new StringBuilder();
        for (UUID m : party.members()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(m);
            String name = sp != null ? sp.getGameProfile().getName() : m.toString().substring(0, 8);
            if (sb.length() > 0) sb.append(", ");
            if (m.equals(party.leader())) sb.append("§6★").append(name).append("§r");
            else sb.append("§f").append(name);
        }
        return sb.toString();
    }

    public static void broadcast(MinecraftServer server, Party party, String msg) {
        for (UUID m : party.members()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(m);
            if (sp != null) sp.sendSystemMessage(Component.literal(msg));
        }
    }

    /** Cleanup on logout: drop pending invites for this player (party membership persists). */
    public static void onLogout(UUID player) {
        INVITES.remove(player);
    }

    /* ================= Kick votes ================= */

    /** A live kick vote within a party. Passes on UNANIMITY of all members except the target. */
    private static final class KickVote {
        final UUID partyId;
        final UUID target;
        final String reason;
        final UUID starter;
        final Set<UUID> yes = new java.util.HashSet<>();
        final Set<UUID> no = new java.util.HashSet<>();
        KickVote(UUID partyId, UUID target, String reason, UUID starter) {
            this.partyId = partyId; this.target = target; this.reason = reason; this.starter = starter;
            this.yes.add(starter); // the starter implicitly votes YES
        }
    }

    private static final Map<UUID, KickVote> VOTES = new HashMap<>(); // partyId -> active vote

    /** Start a kick vote. Reason must be "afk" or "troll". */
    public static String startKickVote(ServerPlayer starter, String targetName, String reason) {
        Party party = partyOf(starter.getUUID());
        if (party == null) return "§e[Groupe] Vous n'êtes dans aucun groupe.";
        if (VOTES.containsKey(party.id())) return "§e[Groupe] Un vote est déjà en cours.";
        String r = reason == null ? "" : reason.trim().toLowerCase();
        if (!r.equals("afk") && !r.equals("troll")) return "§c[Groupe] Raison invalide (afk ou troll).";

        MinecraftServer server = starter.getServer();
        ServerPlayer target = server.getPlayerList().getPlayerByName(targetName);
        if (target == null || !party.isMember(target.getUUID())) {
            return "§c[Groupe] Cible introuvable dans le groupe.";
        }
        if (target.getUUID().equals(starter.getUUID())) return "§c[Groupe] Vous ne pouvez pas vous exclure.";

        // Group of 2 → starter alone is "all others", so it passes immediately.
        KickVote vote = new KickVote(party.id(), target.getUUID(), r, starter.getUUID());
        VOTES.put(party.id(), vote);
        broadcast(server, party, "§e[Groupe] §f" + starter.getGameProfile().getName()
                + " §epropose d'exclure §f" + target.getGameProfile().getName()
                + " §e(raison : " + r + "). Votez dans le Noyau (Exclure → Voter).");
        return evaluate(server, party, vote);
    }

    /** Cast a vote (yes=true). */
    public static String castKickVote(ServerPlayer voter, boolean yes) {
        Party party = partyOf(voter.getUUID());
        if (party == null) return "§e[Groupe] Vous n'êtes dans aucun groupe.";
        KickVote vote = VOTES.get(party.id());
        if (vote == null) return "§e[Groupe] Aucun vote en cours.";
        if (voter.getUUID().equals(vote.target)) return "§c[Groupe] La cible ne peut pas voter.";
        if (yes) { vote.yes.add(voter.getUUID()); vote.no.remove(voter.getUUID()); }
        else { vote.no.add(voter.getUUID()); vote.yes.remove(voter.getUUID()); }
        return evaluate(voter.getServer(), party, vote);
    }

    /** Evaluate a vote: pass on UNANIMITY of all members except the target. */
    private static String evaluate(MinecraftServer server, Party party, KickVote vote) {
        // Required voters = all current members except the target.
        Set<UUID> required = new java.util.HashSet<>(party.members());
        required.remove(vote.target);

        // Any NO → vote fails and is cancelled.
        if (!vote.no.isEmpty()) {
            VOTES.remove(party.id());
            broadcast(server, party, "§a[Groupe] Vote d'exclusion rejeté.");
            return "§a[Groupe] Vote rejeté.";
        }
        // All required voted YES → kick.
        if (vote.yes.containsAll(required)) {
            VOTES.remove(party.id());
            ServerPlayer target = server.getPlayerList().getPlayer(vote.target);
            party.remove(vote.target);
            PLAYER_PARTY.remove(vote.target);
            broadcast(server, party, "§c[Groupe] §f"
                    + (target != null ? target.getGameProfile().getName() : "Un joueur")
                    + " §ca été exclu du groupe (raison : " + vote.reason + ").");
            if (target != null) target.sendSystemMessage(Component.literal(
                    "§c[Groupe] Vous avez été exclu du groupe (raison : " + vote.reason + ")."));
            return "§a[Groupe] Joueur exclu.";
        }
        int have = 0; for (UUID u : required) if (vote.yes.contains(u)) have++;
        return "§e[Groupe] Vote enregistré (" + have + "/" + required.size() + " pour).";
    }

    /** Current vote info for a player's party, or null. Format: target name + reason. */
    @Nullable
    public static String voteInfo(MinecraftServer server, UUID player) {
        Party party = partyOf(player);
        if (party == null) return null;
        KickVote v = VOTES.get(party.id());
        if (v == null) return null;
        ServerPlayer t = server.getPlayerList().getPlayer(v.target);
        return (t != null ? t.getGameProfile().getName() : "?") + "|" + v.reason;
    }
}
