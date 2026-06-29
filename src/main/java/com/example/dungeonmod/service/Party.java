package com.example.dungeonmod.service;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A simple in-memory player group ("party").
 *
 * <p>Parties are ephemeral (server-session lifetime), used to enter dungeons
 * together. The party {@code id} is what a dungeon reserves; a solo player who
 * never made a party is treated as a one-person party whose id equals their own
 * UUID (handled by {@link PartyManager}), which keeps backward compatibility with
 * the previous reservation model.
 */
public class Party {

    private final UUID id;
    private UUID leader;
    private final Set<UUID> members = new LinkedHashSet<>();

    public Party(UUID id, UUID leader) {
        this.id = id;
        this.leader = leader;
        this.members.add(leader);
    }

    public UUID id() { return id; }
    public UUID leader() { return leader; }
    public void setLeader(UUID l) { this.leader = l; }

    public Set<UUID> members() { return members; }
    public boolean isMember(UUID p) { return members.contains(p); }
    public int size() { return members.size(); }

    public void add(UUID p) { members.add(p); }
    public void remove(UUID p) { members.remove(p); }
    public boolean isEmpty() { return members.isEmpty(); }
}
