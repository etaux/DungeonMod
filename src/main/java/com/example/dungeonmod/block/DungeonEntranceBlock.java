package com.example.dungeonmod.block;

import com.example.dungeonmod.blockentity.DungeonEntranceBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.service.PairingManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Glowing entrance block. Pairing flow (admin):
 *  1. Right-click the entrance block → it's remembered as "pending".
 *  2. Right-click the Dungeon Core → links this entrance to that core's dungeon,
 *     and sets the dungeon's entrance position to this block (above it).
 */
public class DungeonEntranceBlock extends BaseEntityBlock {

    public static final MapCodec<DungeonEntranceBlock> CODEC = simpleCodec(DungeonEntranceBlock::new);

    public DungeonEntranceBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DungeonEntranceBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                   Player player, BlockHitResult hit) {
        if (level.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("§c[Donjon] Réservé aux administrateurs."));
            return net.minecraft.world.InteractionResult.CONSUME;
        }

        // Remember this entrance; the next right-click on a Dungeon Core links them.
        PairingManager.setPendingEntrance(player.getUUID(), pos);

        // Show which dungeon (if any) it is already linked to.
        UUID linked = (level.getBlockEntity(pos) instanceof DungeonEntranceBlockEntity be) ? be.getDungeonId() : null;
        String info = "";
        if (linked != null) {
            Dungeon d = DungeonData.get(level.getServer()).byId(linked);
            if (d != null) info = " §7(déjà lié à « " + d.name() + " »)";
        }
        player.sendSystemMessage(Component.literal(
                "§a[Donjon] Entrée sélectionnée" + info + ". §fClic droit sur un Noyau de Donjon pour lier."));
        return net.minecraft.world.InteractionResult.CONSUME;
    }
}
