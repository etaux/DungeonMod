package com.example.dungeonmod.registry;

import com.example.dungeonmod.DungeonMod;
import com.example.dungeonmod.block.DungeonCoreBlock;
import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.menu.DungeonCoreMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModRegistries {
    private ModRegistries() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DungeonMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DungeonMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DungeonMod.MODID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DungeonMod.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DungeonMod.MODID);

    // ---- Dungeon Core block (admin config GUI) ----
    public static final DeferredBlock<DungeonCoreBlock> DUNGEON_CORE = BLOCKS.register(
            "dungeon_core",
            () -> new DungeonCoreBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(3.0F)
                    .noOcclusion()
                    .lightLevel(s -> 7)));

    public static final DeferredItem<BlockItem> DUNGEON_CORE_ITEM = ITEMS.register(
            "dungeon_core",
            () -> new BlockItem(DUNGEON_CORE.get(), new Item.Properties()));

    // ---- Dungeon Architect's Wand ----
    public static final DeferredItem<com.example.dungeonmod.item.DungeonWandItem> DUNGEON_WAND = ITEMS.register(
            "dungeon_wand",
            () -> new com.example.dungeonmod.item.DungeonWandItem(new Item.Properties().stacksTo(1)));

    // ---- Glowing Entrance block ----
    public static final DeferredBlock<com.example.dungeonmod.block.DungeonEntranceBlock> DUNGEON_ENTRANCE = BLOCKS.register(
            "dungeon_entrance",
            () -> new com.example.dungeonmod.block.DungeonEntranceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(3.0F)
                    .lightLevel(s -> 15)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> DUNGEON_ENTRANCE_ITEM = ITEMS.register(
            "dungeon_entrance",
            () -> new BlockItem(DUNGEON_ENTRANCE.get(), new Item.Properties()));

    // ---- Reward Chest block ----
    public static final DeferredBlock<com.example.dungeonmod.block.RewardChestBlock> REWARD_CHEST = BLOCKS.register(
            "reward_chest",
            () -> new com.example.dungeonmod.block.RewardChestBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(3.0F)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> REWARD_CHEST_ITEM = ITEMS.register(
            "reward_chest",
            () -> new BlockItem(REWARD_CHEST.get(), new Item.Properties()));

    // ---- Exit block (teleports player back to the dungeon core) ----
    public static final DeferredBlock<com.example.dungeonmod.block.DungeonExitBlock> DUNGEON_EXIT = BLOCKS.register(
            "dungeon_exit",
            () -> new com.example.dungeonmod.block.DungeonExitBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(3.0F)
                    .lightLevel(s -> 10)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> DUNGEON_EXIT_ITEM = ITEMS.register(
            "dungeon_exit",
            () -> new BlockItem(DUNGEON_EXIT.get(), new Item.Properties()));

    // ---- Dungeon Spawner block (configurable wave spawner) ----
    public static final DeferredBlock<com.example.dungeonmod.block.DungeonSpawnerBlock> DUNGEON_SPAWNER = BLOCKS.register(
            "dungeon_spawner",
            () -> new com.example.dungeonmod.block.DungeonSpawnerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F)
                    .lightLevel(s -> 3)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> DUNGEON_SPAWNER_ITEM = ITEMS.register(
            "dungeon_spawner",
            () -> new BlockItem(DUNGEON_SPAWNER.get(), new Item.Properties()));

    // ---- Block entities ----
    public static final Supplier<BlockEntityType<DungeonCoreBlockEntity>> DUNGEON_CORE_BE =
            BLOCK_ENTITIES.register("dungeon_core",
                    () -> BlockEntityType.Builder.of(DungeonCoreBlockEntity::new, DUNGEON_CORE.get()).build(null));

    public static final Supplier<BlockEntityType<com.example.dungeonmod.blockentity.DungeonEntranceBlockEntity>> DUNGEON_ENTRANCE_BE =
            BLOCK_ENTITIES.register("dungeon_entrance",
                    () -> BlockEntityType.Builder.of(
                            com.example.dungeonmod.blockentity.DungeonEntranceBlockEntity::new,
                            DUNGEON_ENTRANCE.get()).build(null));

    public static final Supplier<BlockEntityType<com.example.dungeonmod.blockentity.RewardChestBlockEntity>> REWARD_CHEST_BE =
            BLOCK_ENTITIES.register("reward_chest",
                    () -> BlockEntityType.Builder.of(
                            com.example.dungeonmod.blockentity.RewardChestBlockEntity::new,
                            REWARD_CHEST.get()).build(null));

    public static final Supplier<BlockEntityType<com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity>> DUNGEON_SPAWNER_BE =
            BLOCK_ENTITIES.register("dungeon_spawner",
                    () -> BlockEntityType.Builder.of(
                            com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity::new,
                            DUNGEON_SPAWNER.get()).build(null));

    // ---- Menus ----
    public static final Supplier<net.minecraft.world.inventory.MenuType<DungeonCoreMenu>> DUNGEON_CORE_MENU =
            MENUS.register("dungeon_core",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(DungeonCoreMenu::new));

    public static final Supplier<net.minecraft.world.inventory.MenuType<com.example.dungeonmod.menu.RewardChestConfigMenu>> REWARD_CHEST_MENU =
            MENUS.register("reward_chest",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.example.dungeonmod.menu.RewardChestConfigMenu::new));

    public static final Supplier<net.minecraft.world.inventory.MenuType<com.example.dungeonmod.menu.RewardLootMenu>> REWARD_LOOT_MENU =
            MENUS.register("reward_loot",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.example.dungeonmod.menu.RewardLootMenu::new));

    public static final Supplier<net.minecraft.world.inventory.MenuType<com.example.dungeonmod.menu.SpawnerConfigMenu>> SPAWNER_MENU =
            MENUS.register("dungeon_spawner",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.example.dungeonmod.menu.SpawnerConfigMenu::new));

    public static final Supplier<net.minecraft.world.inventory.MenuType<com.example.dungeonmod.menu.ObjectiveEditMenu>> OBJECTIVE_MENU =
            MENUS.register("objective_edit",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.example.dungeonmod.menu.ObjectiveEditMenu::new));

    public static final Supplier<net.minecraft.world.inventory.MenuType<com.example.dungeonmod.menu.DungeonConfigMenu>> DUNGEON_CONFIG_MENU =
            MENUS.register("dungeon_config",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.example.dungeonmod.menu.DungeonConfigMenu::new));

    // ---- Creative tab ----
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register(
            "dungeonmod",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dungeonmod"))
                    .icon(() -> new ItemStack(DUNGEON_CORE_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(DUNGEON_CORE_ITEM.get());
                        output.accept(DUNGEON_WAND.get());
                        output.accept(DUNGEON_ENTRANCE_ITEM.get());
                        output.accept(DUNGEON_EXIT_ITEM.get());
                        output.accept(DUNGEON_SPAWNER_ITEM.get());
                        output.accept(REWARD_CHEST_ITEM.get());
                    })
                    .build());

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        CREATIVE_TABS.register(bus);
    }
}
