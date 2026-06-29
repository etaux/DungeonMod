package com.example.dungeonmod.item;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.WandSelection;
import com.example.dungeonmod.service.PairingManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

/**
 * The Dungeon Architect's Wand.
 *  - Click a <b>Reward Chest</b> → remember it; then click a <b>Dungeon Core</b> to link
 *    the chest to that core's dungeon (so it resets with the dungeon).
 *  - Click a <b>Dungeon Core</b> with a pending chest → completes the chest link.
 *  - Click any other block → set the selection corners (Shift = corner 1, normal = corner 2).
 * Admin-only.
 */
public class DungeonWandItem extends Item {

    public DungeonWandItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (!player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("§c[Donjon] Réservé aux administrateurs."));
            return InteractionResult.CONSUME;
        }

        BlockPos pos = ctx.getClickedPos();
        BlockEntity be = player.level().getBlockEntity(pos);

        // 1) Clicked a Reward Chest → remember it for pairing.
        if (be instanceof RewardChestBlockEntity) {
            PairingManager.setPendingChest(player.getUUID(), pos);
            player.sendSystemMessage(Component.literal(
                    "§a[Donjon] Coffre sélectionné. §fCliquez maintenant un Noyau de Donjon pour le lier."));
            return InteractionResult.CONSUME;
        }

        // 1b) Clicked a Spawner → remember it for pairing.
        if (be instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity) {
            PairingManager.setPendingSpawner(player.getUUID(), pos);
            player.sendSystemMessage(Component.literal(
                    "§a[Donjon] Spawner sélectionné. §fCliquez maintenant un Noyau de Donjon pour le lier."));
            return InteractionResult.CONSUME;
        }

        // 2) Clicked a Dungeon Core with a pending chest/spawner → link them.
        if (be instanceof DungeonCoreBlockEntity core) {
            BlockPos pendingChest = PairingManager.consumePendingChest(player.getUUID());
            if (pendingChest != null) {
                return linkChestToCore(player, core, pendingChest);
            }
            BlockPos pendingSpawner = PairingManager.consumePendingSpawner(player.getUUID());
            if (pendingSpawner != null) {
                return linkSpawnerToCore(player, core, pendingSpawner);
            }
            // No pending pairing → let the core handle its own GUI/right-click.
            player.sendSystemMessage(Component.literal(
                    "§7[Donjon] Astuce : cliquez d'abord un Coffre/Spawner, puis ce Noyau, pour les lier."));
            return InteractionResult.CONSUME;
        }

        // 3) Otherwise → selection corners.
        boolean shift = player.isShiftKeyDown();
        if (shift) {
            WandSelection.setPos1(player.getUUID(), pos);
            player.sendSystemMessage(Component.literal("§a[Donjon] Coin 1 défini : " + pos.toShortString()));
        } else {
            WandSelection.setPos2(player.getUUID(), pos);
            player.sendSystemMessage(Component.literal("§a[Donjon] Coin 2 défini : " + pos.toShortString()
                    + " §7(Shift+clic = coin 1)"));
        }
        return InteractionResult.CONSUME;
    }

    private InteractionResult linkChestToCore(ServerPlayer player, DungeonCoreBlockEntity core, BlockPos chestPos) {
        UUID dungeonId = core.getDungeonId();
        if (dungeonId == null) {
            player.sendSystemMessage(Component.literal(
                    "§c[Donjon] Ce noyau n'est lié à aucun donjon. Liez d'abord une sélection."));
            return InteractionResult.CONSUME;
        }
        DungeonData data = DungeonData.get(player.getServer());
        Dungeon dungeon = data.byId(dungeonId);
        if (dungeon == null) {
            player.sendSystemMessage(Component.literal("§c[Donjon] Donjon introuvable."));
            return InteractionResult.CONSUME;
        }
        if (player.level().getBlockEntity(chestPos) instanceof RewardChestBlockEntity chest) {
            chest.setDungeonId(dungeonId);          // bidirectional: chest knows its dungeon
            dungeon.addRewardChest(chestPos);       // and the dungeon lists the chest
            data.markDirty();
            player.sendSystemMessage(Component.literal(
                    "§a[Donjon] Coffre lié à « " + dungeon.name() + " » ! Il se réinitialisera avec le donjon."));
        } else {
            player.sendSystemMessage(Component.literal("§c[Donjon] Le coffre n'existe plus."));
        }
        return InteractionResult.CONSUME;
    }

    private InteractionResult linkSpawnerToCore(ServerPlayer player, DungeonCoreBlockEntity core, BlockPos spawnerPos) {
        UUID dungeonId = core.getDungeonId();
        if (dungeonId == null) {
            player.sendSystemMessage(Component.literal(
                    "§c[Donjon] Ce noyau n'est lié à aucun donjon. Liez d'abord une sélection."));
            return InteractionResult.CONSUME;
        }
        DungeonData data = DungeonData.get(player.getServer());
        Dungeon dungeon = data.byId(dungeonId);
        if (dungeon == null) {
            player.sendSystemMessage(Component.literal("§c[Donjon] Donjon introuvable."));
            return InteractionResult.CONSUME;
        }
        if (player.level().getBlockEntity(spawnerPos)
                instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity spawner) {
            spawner.setDungeonId(dungeonId);
            dungeon.addSpawner(spawnerPos);
            data.markDirty();
            player.sendSystemMessage(Component.literal(
                    "§a[Donjon] Spawner lié à « " + dungeon.name() + " » ! Il s'active/réinitialise avec le donjon."));
        } else {
            player.sendSystemMessage(Component.literal("§c[Donjon] Le spawner n'existe plus."));
        }
        return InteractionResult.CONSUME;
    }
}
