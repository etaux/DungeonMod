package com.example.dungeonmod.client;

import com.example.dungeonmod.network.CoreInfoSyncPayload;

/**
 * Receives the live-info payload and stores it in {@link LiveInfo}. Kept separate
 * so the network registration doesn't pull in heavier client classes. Only touches
 * plain data, so it is safe even if loaded on a dedicated server (it just won't be).
 */
public final class LiveInfoClient {
    private LiveInfoClient() {}

    public static void accept(CoreInfoSyncPayload payload) {
        LiveInfo.update(payload.partyText(), payload.cooldownText(), payload.statusText());
    }
}
