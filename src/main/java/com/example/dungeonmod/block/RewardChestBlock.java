package com.example.dungeonmod.block;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.menu.RewardChestConfigMenu;
import com.example.dungeonmod.service.RewardService;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Configurable reward chest.
 *  - <b>Admin + Shift + right-click</b> → open the loot configuration GUI.
 *  - <b>Anyone, right-click</b> → claim the per-player loot (if unlocked & not yet claimed).
 */
public class RewardChestBlock extends BaseEntityBlock {

    public static final MapCodec<RewardChestBlock> CODEC = simpleCodec(RewardChestBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public RewardChestBlock(Properties props) {
        super(props);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RewardChestBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type,
                com.example.dungeonmod.registry.ModRegistries.REWARD_CHEST_BE.get(),
                RewardChestBlockEntity::serverTick);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                   Player player, BlockHitResult hit) {
        if (level.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof RewardChestBlockEntity be)) {
            return net.minecraft.world.InteractionResult.PASS;
        }

        // Admin + sneak → configuration GUI.
        if (player.hasPermissions(2) && player.isShiftKeyDown()) {
            final BlockPos bePos = pos;
            player.openMenu(new MenuProvider() {
                @Override public Component getDisplayName() { return Component.literal("Coffre de récompense — config"); }
                @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                    return new RewardChestConfigMenu(id, inv, bePos);
                }
            }, buf -> {
                buf.writeBlockPos(pos);
                java.util.List<String> names = (level.getServer() != null)
                        ? com.example.dungeonmod.data.ChestPresetData.get(level.getServer()).names()
                        : java.util.List.of();
                buf.writeVarInt(names.size());
                for (String n : names) buf.writeUtf(n);
            });
            return net.minecraft.world.InteractionResult.CONSUME;
        }

        // Otherwise → open the per-player loot view (rolls the first time).
        String denial = RewardService.checkLock(player, be);
        if (denial != null) {
            player.sendSystemMessage(Component.literal(denial));
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        final BlockPos bePos = pos;
        player.openMenu(new MenuProvider() {
            @Override public Component getDisplayName() { return Component.literal("Coffre de récompense"); }
            @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return new com.example.dungeonmod.menu.RewardLootMenu(id, inv, bePos);
            }
        }, buf -> buf.writeBlockPos(pos));
        return net.minecraft.world.InteractionResult.CONSUME;
    }
}
