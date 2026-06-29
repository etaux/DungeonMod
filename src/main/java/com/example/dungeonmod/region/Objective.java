package com.example.dungeonmod.region;

import net.minecraft.nbt.CompoundTag;

/**
 * A single dungeon objective.
 *
 * <p>A dungeon may hold several independent objectives. Each one has:
 * <ul>
 *   <li>a short text <b>id</b> (free text, e.g. "boss", "phase1") used to link
 *       reward chests to it — a chest unlocks when ITS objective is done;</li>
 *   <li>a free-text <b>description</b> shown to players;</li>
 *   <li>a <b>type</b> (kill a boss, kill N mobs, or manual) and its parameters;</li>
 *   <li>a runtime <b>done</b> flag and a kill <b>progress</b> counter.</li>
 * </ul>
 *
 * <p>Objectives are independent: completing one only unlocks the chests bound to
 * its id; there is no global "dungeon completed" gate.
 */
public class Objective {

    public enum Type { KILL_BOSS, KILL_COUNT, MANUAL }

    private String id;                 // free-text identifier, unique within a dungeon
    private String description;        // free-text shown to players
    private Type type = Type.KILL_BOSS;
    private String target = "minecraft:wither"; // entity id for KILL_BOSS / KILL_COUNT
    private int count = 1;             // for KILL_COUNT

    // ---- runtime ----
    private boolean done = false;
    private int progress = 0;

    public Objective(String id, String description) {
        this.id = id == null ? "" : id;
        this.description = description == null ? "" : description;
    }

    private Objective() {}

    /* ---- getters / setters ---- */
    public String id() { return id; }
    public void setId(String v) { this.id = v == null ? "" : v; }

    public String description() { return description; }
    public void setDescription(String v) { this.description = v == null ? "" : v; }

    public Type type() { return type; }
    public void setType(Type t) { this.type = t; }

    public String target() { return target; }
    public void setTarget(String t) { this.target = t == null ? "" : t; }

    public int count() { return count; }
    public void setCount(int c) { this.count = Math.max(1, c); }

    public boolean done() { return done; }
    public void setDone(boolean v) { this.done = v; }

    public int progress() { return progress; }
    public void setProgress(int v) { this.progress = Math.max(0, v); }

    /** Reset only the runtime state (keeps the definition). */
    public void resetRun() {
        this.done = false;
        this.progress = 0;
    }

    /** Human-readable summary of what this objective requires. */
    public String summary() {
        return switch (type) {
            case KILL_BOSS -> "Tuer le boss (" + shortId(target) + ")";
            case KILL_COUNT -> "Tuer " + count + "x " + shortId(target);
            case MANUAL -> "Manuel (déclenché par l'admin)";
        };
    }

    private static String shortId(String id) {
        int i = id.indexOf(':');
        return i >= 0 ? id.substring(i + 1) : id;
    }

    /* ---- persistence ---- */
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("desc", description);
        t.putString("type", type.name());
        t.putString("target", target);
        t.putInt("count", count);
        t.putBoolean("done", done);
        t.putInt("progress", progress);
        return t;
    }

    public static Objective load(CompoundTag t) {
        Objective o = new Objective();
        o.id = t.getString("id");
        o.description = t.getString("desc");
        try { o.type = Type.valueOf(t.getString("type")); }
        catch (IllegalArgumentException ignored) { o.type = Type.KILL_BOSS; }
        o.target = t.getString("target");
        o.count = Math.max(1, t.getInt("count"));
        o.done = t.getBoolean("done");
        o.progress = t.getInt("progress");
        return o;
    }
}
