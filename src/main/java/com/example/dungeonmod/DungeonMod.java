package com.example.dungeonmod;

import com.example.dungeonmod.command.DungeonCommands;
import com.example.dungeonmod.config.DungeonConfig;
import com.example.dungeonmod.event.DungeonEventHandler;
import com.example.dungeonmod.registry.ModRegistries;
import com.example.dungeonmod.service.InstanceManager;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * DungeonMod — instanced dungeons with a GUI-first workflow.
 *
 * MVP design:
 *  - Admins define a dungeon by selecting a pre-built world area (a "template").
 *  - A dungeon has an objective (e.g. kill the boss) and reward chests.
 *  - Reward chests stay LOCKED until the objective is met for that run.
 *  - "Instancing" = reserving a pre-built area for one group at a time.
 *  - Most actions go through GUIs to minimise typed commands.
 */
@Mod(DungeonMod.MODID)
public class DungeonMod {
    public static final String MODID = "dungeonmod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DungeonMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, DungeonConfig.SPEC);

        ModRegistries.register(modEventBus);

        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new DungeonEventHandler());

        LOGGER.info("[DungeonMod] Constructed.");
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        DungeonCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        InstanceManager.tick(event.getServer());
        com.example.dungeonmod.instance.InstanceCopyService.tick(event.getServer());
        com.example.dungeonmod.instance.ActiveInstanceManager.tick(event.getServer());
        com.example.dungeonmod.service.LiveInfoService.tick(event.getServer());
        com.example.dungeonmod.instance.AdventureModeService.tick(event.getServer());
    }

    @SubscribeEvent
    public void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        // Runtime instances don't survive a restart: wipe stale state & rescue stranded players.
        com.example.dungeonmod.instance.ActiveInstanceManager.onServerStarted(event.getServer());
    }
}
