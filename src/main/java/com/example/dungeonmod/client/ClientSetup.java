package com.example.dungeonmod.client;

import com.example.dungeonmod.DungeonMod;
import com.example.dungeonmod.client.screen.DungeonCoreScreen;
import com.example.dungeonmod.registry.ModRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = DungeonMod.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistries.DUNGEON_CORE_MENU.get(), DungeonCoreScreen::new);
        event.register(ModRegistries.REWARD_CHEST_MENU.get(),
                com.example.dungeonmod.client.screen.RewardChestConfigScreen::new);
        event.register(ModRegistries.REWARD_LOOT_MENU.get(),
                com.example.dungeonmod.client.screen.RewardLootScreen::new);
        event.register(ModRegistries.SPAWNER_MENU.get(),
                com.example.dungeonmod.client.screen.SpawnerConfigScreen::new);
        event.register(ModRegistries.OBJECTIVE_MENU.get(),
                com.example.dungeonmod.client.screen.ObjectiveEditScreen::new);
        event.register(ModRegistries.DUNGEON_CONFIG_MENU.get(),
                com.example.dungeonmod.client.screen.DungeonConfigScreen::new);
    }

    @SubscribeEvent
    public static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistries.REWARD_CHEST_BE.get(),
                com.example.dungeonmod.client.render.RewardChestRenderer::new);
    }
}
