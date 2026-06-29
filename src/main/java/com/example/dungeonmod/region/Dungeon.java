package com.example.dungeonmod.region;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A dungeon template = a pre-built world area (box) with:
 *  - a name and an optional free-text description,
 *  - a list of independent {@link Objective}s (each with an id + description),
 *  - a list of reward chest positions (each chest stores which objective id unlocks it),
 *  - a list of linked spawner positions,
 *  - an entrance position (where players are teleported / spawned),
 *  - a runtime "run" state (who reserved it, per-objective progress, timing).
 */
public class Dungeon {

    /** Legacy enum kept for save migration only. New code uses {@link Objective.Type}. */
    public enum ObjectiveType { KILL_BOSS, KILL_COUNT, MANUAL }

    private final UUID id;
    private String name;
    private String description = "";

    private final ResourceKey<Level> dimension;
    private int minX, minY, minZ, maxX, maxY, maxZ;

    @Nullable private BlockPos entrance;
    @Nullable private BlockPos corePos; // position of the linked Dungeon Core (exit target)

    // Objectives (independent).
    private final List<Objective> objectives = new ArrayList<>();

    // Reward chests (positions inside the area).
    private final List<BlockPos> rewardChests = new ArrayList<>();

    // Linked spawner positions (stay alive with the dungeon).
    private final List<BlockPos> spawners = new ArrayList<>();

    // ---- Runtime run state (not the template itself) ----
    @Nullable private UUID reservedBy;   // group/player id currently running it
    private long runStartTick = -1;
    private long lastSeenTick = -1;      // last time a group member was inside
    private long lastResetTick = -1;     // game time of last reset (for auto-reset cooldown)
    private int resetCooldownHours = -1; // per-dungeon override (-1 = use config default)
    // Per-dungeon overrides of server config (-1 = use server default).
    private int relockOnResetOverride = -1;   // -1=default, 0=off, 1=on
    private int maxRunSecondsOverride = -1;   // -1=default
    private int idleTimeoutSecondsOverride = -1; // -1=default
    // When the last member left the dungeon, the cooldown countdown begins from here (-1 = not pending).
    private long cooldownStartedTick = -1;
    private int maxGroupSizeOverride = -1; // per-dungeon override (-1 = server default)
    private boolean instanced = true;      // always instanced (on-site mode removed)
    // Remaining cooldown time (ticks) while the dungeon is empty after a run; -1 = no cooldown pending.
    // This is FROZEN (not decremented) whenever a participant is inside (pause behaviour).
    private long cooldownRemainingTicks = -1;
    // Everyone who participated in the current run (start members + late joiners). Used to
    // decide who may PAUSE the cooldown by returning — even if they later left the party.
    private final Set<UUID> participants = new LinkedHashSet<>();
    // Runtime-only: true while the cooldown is currently frozen by a returning participant
    // (used to send the "paused" chat message only once per re-entry).
    private transient boolean cooldownPaused = false;

    public Dungeon(UUID id, String name, ResourceKey<Level> dimension, BlockPos a, BlockPos b) {
        this.id = id;
        this.name = name;
        this.dimension = dimension;
        this.minX = Math.min(a.getX(), b.getX());
        this.minY = Math.min(a.getY(), b.getY());
        this.minZ = Math.min(a.getZ(), b.getZ());
        this.maxX = Math.max(a.getX(), b.getX());
        this.maxY = Math.max(a.getY(), b.getY());
        this.maxZ = Math.max(a.getZ(), b.getZ());
        // Start with one default objective so existing GUIs keep working.
        this.objectives.add(new Objective("principal", "Objectif principal"));
    }

    private Dungeon(UUID id, ResourceKey<Level> dimension) {
        this.id = id;
        this.dimension = dimension;
    }

    // ---- Geometry ----
    public boolean contains(ResourceKey<Level> dim, BlockPos pos) {
        return dim.equals(dimension)
                && pos.getX() >= minX && pos.getX() <= maxX
                && pos.getY() >= minY && pos.getY() <= maxY
                && pos.getZ() >= minZ && pos.getZ() <= maxZ;
    }

    // ---- Getters / setters ----
    public UUID id() { return id; }
    public String name() { return name; }
    public void setName(String n) { this.name = n; }
    public String description() { return description; }
    public void setDescription(String d) { this.description = d == null ? "" : d; }
    public ResourceKey<Level> dimension() { return dimension; }

    public BlockPos min() { return new BlockPos(minX, minY, minZ); }
    public BlockPos max() { return new BlockPos(maxX, maxY, maxZ); }

    @Nullable public BlockPos entrance() { return entrance; }
    public void setEntrance(@Nullable BlockPos p) { this.entrance = p; }

    @Nullable public BlockPos corePos() { return corePos; }
    public void setCorePos(@Nullable BlockPos p) { this.corePos = p == null ? null : p.immutable(); }

    // ---- Objectives ----
    public List<Objective> objectives() { return objectives; }

    @Nullable
    public Objective objectiveById(String objId) {
        if (objId == null) return null;
        for (Objective o : objectives) if (o.id().equalsIgnoreCase(objId)) return o;
        return null;
    }

    /** Add a new objective, auto-generating a unique id if the given one collides/blank. */
    public Objective addObjective(String desiredId, String desc) {
        String base = (desiredId == null || desiredId.isBlank()) ? "obj" : desiredId.trim();
        String finalId = base;
        int n = 1;
        while (objectiveById(finalId) != null) { finalId = base + (++n); }
        Objective o = new Objective(finalId, desc == null ? "" : desc);
        objectives.add(o);
        return o;
    }

    public boolean removeObjective(String objId) {
        return objectives.removeIf(o -> o.id().equalsIgnoreCase(objId));
    }

    /** True when every objective is done (used only for messaging / exit flavour). */
    public boolean allObjectivesDone() {
        if (objectives.isEmpty()) return false;
        for (Objective o : objectives) if (!o.done()) return false;
        return true;
    }

    // ---- Reward chests ----
    public List<BlockPos> rewardChests() { return rewardChests; }
    public void addRewardChest(BlockPos p) { if (!rewardChests.contains(p)) rewardChests.add(p.immutable()); }
    public void removeRewardChest(BlockPos p) { rewardChests.remove(p); }

    // ---- Spawners ----
    public List<BlockPos> spawners() { return spawners; }
    public void addSpawner(BlockPos p) { if (!spawners.contains(p)) spawners.add(p.immutable()); }
    public void removeSpawner(BlockPos p) { spawners.remove(p); }

    // ---- Run state ----
    @Nullable public UUID reservedBy() { return reservedBy; }
    public void setReservedBy(@Nullable UUID id) { this.reservedBy = id; }
    public boolean isReserved() { return reservedBy != null; }

    public long runStartTick() { return runStartTick; }
    public void setRunStartTick(long t) { this.runStartTick = t; }
    public long lastSeenTick() { return lastSeenTick; }
    public void setLastSeenTick(long t) { this.lastSeenTick = t; }
    public long lastResetTick() { return lastResetTick; }
    public void setLastResetTick(long t) { this.lastResetTick = t; }

    /** Per-dungeon auto-reset cooldown in hours, or -1 to use the server config default. */
    public int resetCooldownHours() { return resetCooldownHours; }
    public void setResetCooldownHours(int h) { this.resetCooldownHours = h; }

    public int relockOnResetOverride() { return relockOnResetOverride; }
    public void setRelockOnResetOverride(int v) { this.relockOnResetOverride = v; }

    public int maxRunSecondsOverride() { return maxRunSecondsOverride; }
    public void setMaxRunSecondsOverride(int v) { this.maxRunSecondsOverride = v; }

    public int idleTimeoutSecondsOverride() { return idleTimeoutSecondsOverride; }
    public void setIdleTimeoutSecondsOverride(int v) { this.idleTimeoutSecondsOverride = v; }

    public long cooldownStartedTick() { return cooldownStartedTick; }
    public void setCooldownStartedTick(long t) { this.cooldownStartedTick = t; }

    public int maxGroupSizeOverride() { return maxGroupSizeOverride; }
    public void setMaxGroupSizeOverride(int v) { this.maxGroupSizeOverride = v; }

    public boolean instanced() { return instanced; }
    public void setInstanced(boolean v) { this.instanced = v; }

    public long cooldownRemainingTicks() { return cooldownRemainingTicks; }
    public void setCooldownRemainingTicks(long t) { this.cooldownRemainingTicks = t; }

    public Set<UUID> participants() { return participants; }
    public void addParticipant(UUID id) { if (id != null) participants.add(id); }
    public boolean isParticipant(UUID id) { return id != null && participants.contains(id); }

    public boolean cooldownPaused() { return cooldownPaused; }
    public void setCooldownPaused(boolean v) { this.cooldownPaused = v; }

    /** Reset the runtime run state (keeps the template). */
    public void resetRun() {
        this.reservedBy = null;
        this.runStartTick = -1;
        this.lastSeenTick = -1;
        this.cooldownStartedTick = -1;
        this.cooldownRemainingTicks = -1;
        this.participants.clear();
        for (Objective o : objectives) o.resetRun();
    }

    // ---- Persistence ----
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name == null ? "" : name);
        t.putString("description", description == null ? "" : description);
        t.putString("dim", dimension.location().toString());
        t.putInt("minX", minX); t.putInt("minY", minY); t.putInt("minZ", minZ);
        t.putInt("maxX", maxX); t.putInt("maxY", maxY); t.putInt("maxZ", maxZ);
        if (entrance != null) t.putLong("entrance", entrance.asLong());
        if (corePos != null) t.putLong("corePos", corePos.asLong());

        ListTag objs = new ListTag();
        for (Objective o : objectives) objs.add(o.save());
        t.put("objectives", objs);

        long[] chests = new long[rewardChests.size()];
        for (int i = 0; i < rewardChests.size(); i++) chests[i] = rewardChests.get(i).asLong();
        t.put("chests", new LongArrayTag(chests));

        long[] sp = new long[spawners.size()];
        for (int i = 0; i < spawners.size(); i++) sp[i] = spawners.get(i).asLong();
        t.put("spawners", new LongArrayTag(sp));

        // run state
        if (reservedBy != null) t.putUUID("reservedBy", reservedBy);
        t.putLong("runStartTick", runStartTick);
        t.putLong("lastSeenTick", lastSeenTick);
        t.putLong("lastResetTick", lastResetTick);
        t.putInt("resetCooldownHours", resetCooldownHours);
        t.putInt("relockOnResetOverride", relockOnResetOverride);
        t.putInt("maxRunSecondsOverride", maxRunSecondsOverride);
        t.putInt("idleTimeoutSecondsOverride", idleTimeoutSecondsOverride);
        t.putLong("cooldownStartedTick", cooldownStartedTick);
        t.putInt("maxGroupSizeOverride", maxGroupSizeOverride);
        t.putBoolean("instanced", instanced);
        t.putLong("cooldownRemainingTicks", cooldownRemainingTicks);
        long[] parts = new long[participants.size() * 2];
        int pi = 0;
        for (UUID u : participants) {
            parts[pi++] = u.getMostSignificantBits();
            parts[pi++] = u.getLeastSignificantBits();
        }
        t.putLongArray("participants", parts);
        return t;
    }

    public static Dungeon load(CompoundTag t) {
        ResourceKey<Level> dim = ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION,
                ResourceLocation.parse(t.getString("dim")));
        Dungeon d = new Dungeon(t.getUUID("id"), dim);
        d.name = t.getString("name");
        d.description = t.getString("description");
        d.minX = t.getInt("minX"); d.minY = t.getInt("minY"); d.minZ = t.getInt("minZ");
        d.maxX = t.getInt("maxX"); d.maxY = t.getInt("maxY"); d.maxZ = t.getInt("maxZ");
        if (t.contains("entrance")) d.entrance = BlockPos.of(t.getLong("entrance"));
        if (t.contains("corePos")) d.corePos = BlockPos.of(t.getLong("corePos"));

        // New format: list of objectives.
        if (t.contains("objectives", Tag.TAG_LIST)) {
            ListTag objs = t.getList("objectives", Tag.TAG_COMPOUND);
            for (int i = 0; i < objs.size(); i++) d.objectives.add(Objective.load(objs.getCompound(i)));
        } else {
            // Legacy migration: a single objective stored on the dungeon itself.
            Objective o = new Objective("principal", "Objectif principal");
            try { o.setType(Objective.Type.valueOf(t.getString("objType"))); }
            catch (IllegalArgumentException ignored) { o.setType(Objective.Type.KILL_BOSS); }
            if (t.contains("objTarget")) o.setTarget(t.getString("objTarget"));
            if (t.contains("objCount")) o.setCount(Math.max(1, t.getInt("objCount")));
            o.setDone(t.getBoolean("objectiveDone"));
            o.setProgress(t.getInt("killProgress"));
            d.objectives.add(o);
        }
        if (d.objectives.isEmpty()) d.objectives.add(new Objective("principal", "Objectif principal"));

        if (t.contains("chests", Tag.TAG_LONG_ARRAY)) {
            for (long l : t.getLongArray("chests")) d.rewardChests.add(BlockPos.of(l));
        }
        if (t.contains("spawners", Tag.TAG_LONG_ARRAY)) {
            for (long l : t.getLongArray("spawners")) d.spawners.add(BlockPos.of(l));
        }
        if (t.hasUUID("reservedBy")) d.reservedBy = t.getUUID("reservedBy");
        d.runStartTick = t.getLong("runStartTick");
        d.lastSeenTick = t.getLong("lastSeenTick");
        d.lastResetTick = t.contains("lastResetTick") ? t.getLong("lastResetTick") : -1;
        d.resetCooldownHours = t.contains("resetCooldownHours") ? t.getInt("resetCooldownHours") : -1;
        d.relockOnResetOverride = t.contains("relockOnResetOverride") ? t.getInt("relockOnResetOverride") : -1;
        d.maxRunSecondsOverride = t.contains("maxRunSecondsOverride") ? t.getInt("maxRunSecondsOverride") : -1;
        d.idleTimeoutSecondsOverride = t.contains("idleTimeoutSecondsOverride") ? t.getInt("idleTimeoutSecondsOverride") : -1;
        d.cooldownStartedTick = t.contains("cooldownStartedTick") ? t.getLong("cooldownStartedTick") : -1;
        d.maxGroupSizeOverride = t.contains("maxGroupSizeOverride") ? t.getInt("maxGroupSizeOverride") : -1;
        d.instanced = !t.contains("instanced") || t.getBoolean("instanced"); // default true
        d.cooldownRemainingTicks = t.contains("cooldownRemainingTicks") ? t.getLong("cooldownRemainingTicks") : -1;
        if (t.contains("participants", Tag.TAG_LONG_ARRAY)) {
            long[] parts = t.getLongArray("participants");
            for (int i = 0; i + 1 < parts.length; i += 2) {
                d.participants.add(new UUID(parts[i], parts[i + 1]));
            }
        }
        return d;
    }
}
