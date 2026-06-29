package com.example.dungeonmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side configuration. File: world/serverconfig/dungeonmod-server.toml
 */
public final class DungeonConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue MAX_RUN_SECONDS;
    public static final ModConfigSpec.IntValue RESERVE_TIMEOUT_SECONDS;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_OBJECTIVE_COMPLETE;
    public static final ModConfigSpec.BooleanValue RELOCK_ON_RESET;
    public static final ModConfigSpec.IntValue AUTO_RESET_COOLDOWN_HOURS;
    public static final ModConfigSpec.IntValue MAX_GROUP_SIZE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("DungeonMod — instanced dungeon settings").push("dungeon");
        MAX_RUN_SECONDS = b
                .comment("Maximum duration of a dungeon run before it auto-resets (0 = no limit).")
                .defineInRange("maxRunSeconds", 3600, 0, Integer.MAX_VALUE);
        RESERVE_TIMEOUT_SECONDS = b
                .comment("If no player from the group is inside the dungeon for this long, the run is released.")
                .defineInRange("reserveTimeoutSeconds", 300, 10, Integer.MAX_VALUE);
        ANNOUNCE_OBJECTIVE_COMPLETE = b
                .comment("Broadcast a message to the group when the objective is completed.")
                .define("announceObjectiveComplete", true);
        RELOCK_ON_RESET = b
                .comment("Re-lock the reward chests when a dungeon run resets.")
                .define("relockOnReset", true);
        AUTO_RESET_COOLDOWN_HOURS = b
                .comment("Default auto-reset cooldown (hours) after a dungeon was last reset.",
                         "When this much time has elapsed since the last reset, the dungeon",
                         "auto-resets again (relocks chests, clears per-player loot). 0 = disabled.",
                         "Admins can override per-dungeon with /dungeon resetcooldown.")
                .defineInRange("autoResetCooldownHours", 24, 0, 24 * 365);
        MAX_GROUP_SIZE = b
                .comment("Default maximum players per party allowed to enter a dungeon together.",
                         "0 = unlimited. Admins can override per-dungeon in the Core config GUI.")
                .defineInRange("maxGroupSize", 4, 0, 100);
        b.pop();

        SPEC = b.build();
    }

    private DungeonConfig() {}
}
