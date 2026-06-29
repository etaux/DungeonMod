package com.example.dungeonmod.block;

import com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity;
import com.example.dungeonmod.menu.SpawnerConfigMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Configurable dungeon spawner.
 *  - <b>Admin, right-click</b> → open the spawner configuration GUI.
 *  - Spawns waves only while its linked dungeon's run is active.
 *  - Linked to a dungeon with the Architect's Wand (click spawner, then core).
 */
public class DungeonSpawnerBlock extends BaseEntityBlock {

    public static final MapCodec<DungeonSpawnerBlock> CODEC = simpleCodec(DungeonSpawnerBlock::new);

    public DungeonSpawnerBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DungeonSpawnerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type,
                com.example.dungeonmod.registry.ModRegistries.DUNGEON_SPAWNER_BE.get(),
                DungeonSpawnerBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        // When the spawner is broken, unlink it from its dungeon to avoid stale references.
        if (!level.isClientSide && !state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof DungeonSpawnerBlockEntity be
                && be.getDungeonId() != null && level.getServer() != null) {
            var data = com.example.dungeonmod.data.DungeonData.get(level.getServer());
            var dungeon = data.byId(be.getDungeonId());
            if (dungeon != null) {
                dungeon.removeSpawner(pos);
                data.markDirty();
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof DungeonSpawnerBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("§c[Donjon] Réservé aux administrateurs."));
            return InteractionResult.CONSUME;
        }

        final BlockPos bePos = pos;
        player.openMenu(new MenuProvider() {
            @Override public Component getDisplayName() { return Component.literal("Spawner de Donjon — config"); }
            @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return new SpawnerConfigMenu(id, inv, bePos);
            }
        }, buf -> {
            buf.writeBlockPos(pos);
            java.util.List<String> presets = (level.getServer() != null)
                    ? com.example.dungeonmod.integration.EasyNpcIntegration.listWorldPresets(level.getServer())
                    : java.util.List.of();
            buf.writeVarInt(presets.size());
            for (String n : presets) buf.writeUtf(n);
        });
        return InteractionResult.CONSUME;
    }
}
