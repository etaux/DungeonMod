package com.example.dungeonmod.client;

/**
 * Client-only holder for the latest live info pushed by the server, so open
 * DungeonMod screens (Core, Config) can display party/cooldown in real time.
 */
public final class LiveInfo {
    private LiveInfo() {}

    public static volatile String partyText = "";
    public static volatile String cooldownText = "";
    public static volatile String statusText = "";
    public static volatile boolean hasData = false;

    public static void update(String party, String cooldown, String status) {
        partyText = party;
        cooldownText = cooldown;
        statusText = status;
        hasData = true;
    }

    public static void clear() {
        hasData = false;
        partyText = "";
        cooldownText = "";
        statusText = "";
    }
}
