package com.example.dungeonmod.block;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.menu.DungeonCoreMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * The Dungeon Core: the GUI hub. Right-click opens a menu where:
 *  - admins configure / link the dungeon,
 *  - players start or enter a dungeon run.
 */
public class DungeonCoreBlock extends BaseEntityBlock {

    public static final MapCodec<DungeonCoreBlock> CODEC = simpleCodec(DungeonCoreBlock::new);

    public DungeonCoreBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DungeonCoreBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                   Player player, BlockHitResult hit) {
        if (level.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof DungeonCoreBlockEntity be)) {
            return net.minecraft.world.InteractionResult.PASS;
        }

        // If the player has a pending entrance (from right-clicking an entrance block),
        // link them instead of opening the GUI.
        if (player.hasPermissions(2)) {
            java.util.UUID dungeonId = be.getDungeonId();
            net.minecraft.core.BlockPos pendingEntrance =
                    com.example.dungeonmod.service.PairingManager.peekPendingEntrance(player.getUUID());
            if (pendingEntrance != null) {
                com.example.dungeonmod.service.PairingManager.consumePendingEntrance(player.getUUID());
                if (dungeonId == null) {
                    player.sendSystemMessage(Component.literal(
                            "§c[Donjon] Ce noyau n'est lié à aucun donjon. Liez d'abord une sélection."));
                    return net.minecraft.world.InteractionResult.CONSUME;
                }
                var data = com.example.dungeonmod.data.DungeonData.get(level.getServer());
                var dungeon = data.byId(dungeonId);
                if (dungeon == null) {
                    player.sendSystemMessage(Component.literal("§c[Donjon] Donjon introuvable."));
                    return net.minecraft.world.InteractionResult.CONSUME;
                }
                // Link the entrance block to the dungeon and set the entrance position (above it).
                if (level.getBlockEntity(pendingEntrance) instanceof
                        com.example.dungeonmod.blockentity.DungeonEntranceBlockEntity entranceBe) {
                    entranceBe.setDungeonId(dungeonId);
                }
                dungeon.setEntrance(pendingEntrance.above());
                data.markDirty();
                player.sendSystemMessage(Component.literal(
                        "§a[Donjon] Entrée liée à « " + dungeon.name() + " » !"));
                return net.minecraft.world.InteractionResult.CONSUME;
            }
        }

        // Self-heal: make sure the linked dungeon knows where its core is (for the Exit block).
        // This fixes dungeons created before corePos was tracked.
        if (be.getDungeonId() != null) {
            var data = com.example.dungeonmod.data.DungeonData.get(level.getServer());
            var dungeon = data.byId(be.getDungeonId());
            if (dungeon != null && (dungeon.corePos() == null || !dungeon.corePos().equals(pos))) {
                dungeon.setCorePos(pos);
                data.markDirty();
            }
        }

        final BlockPos bePos = pos;
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("Noyau de Donjon");
            }

            @Nullable
            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return new DungeonCoreMenu(id, inv, bePos);
            }
        }, buf -> new DungeonCoreMenu(0, player.getInventory(), bePos).writeToBuffer(buf));
        return net.minecraft.world.InteractionResult.CONSUME;
    }
}
