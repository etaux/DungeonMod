package com.example.dungeonmod.block;

import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Exit block placed inside a dungeon. Right-clicking it teleports the player to
 * the linked Dungeon Core (whether the objectives are finished or not), so players
 * can always leave. The exit resolves "its" dungeon from its position (it must be
 * inside the dungeon box).
 */
public class DungeonExitBlock extends Block {

    public static final MapCodec<DungeonExitBlock> CODEC = simpleCodec(DungeonExitBlock::new);

    public DungeonExitBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || sp.getServer() == null) {
            return InteractionResult.CONSUME;
        }

        DungeonData data = DungeonData.get(sp.getServer());

        // Inside a live instance? Resolve the template core and teleport out.
        if (level.dimension().equals(com.example.dungeonmod.instance.InstanceDimension.LEVEL_KEY)
                && level instanceof ServerLevel sl) {
            var ai = com.example.dungeonmod.instance.ActiveInstanceManager.instanceAt(sl, pos);
            if (ai != null) {
                Dungeon tmpl = data.byId(ai.templateDungeonId);
                BlockPos core = tmpl != null ? tmpl.corePos() : null;
                ServerLevel coreLvl = (tmpl != null) ? sp.getServer().getLevel(tmpl.dimension()) : null;
                if (tmpl == null || core == null || coreLvl == null) {
                    // Fallback: send to the overworld spawn if the template is gone.
                    ServerLevel ow = sp.getServer().overworld();
                    BlockPos s = ow.getSharedSpawnPos();
                    sp.teleportTo(ow, s.getX() + 0.5, s.getY() + 1.0, s.getZ() + 0.5, sp.getYRot(), sp.getXRot());
                } else {
                    sp.teleportTo(coreLvl, core.getX() + 0.5, core.getY() + 1.0, core.getZ() + 0.5,
                            sp.getYRot(), sp.getXRot());
                }
                // Restore the player's previous game mode immediately on exit.
                com.example.dungeonmod.instance.AdventureModeService.restoreNow(sp);
                sp.sendSystemMessage(Component.literal("§a[Donjon] Vous quittez votre instance de « "
                        + (tmpl != null ? tmpl.name() : "?") + " »."
                        + (ai.allObjectivesDone() ? " §7(objectifs accomplis ✔)" : " §7(non terminé)")));
                return InteractionResult.CONSUME;
            }
        }

        Dungeon d = data.at(level.dimension(), pos);
        if (d == null) {
            sp.sendSystemMessage(Component.literal(
                    "§e[Donjon] Cette sortie n'est dans aucune zone de donjon."));
            return InteractionResult.CONSUME;
        }

        BlockPos target = d.corePos();
        if (target == null) {
            sp.sendSystemMessage(Component.literal(
                    "§c[Donjon] Aucun Noyau lié à ce donjon (impossible de sortir ici)."));
            return InteractionResult.CONSUME;
        }

        ServerLevel coreLevel = sp.getServer().getLevel(d.dimension());
        if (coreLevel == null) {
            sp.sendSystemMessage(Component.literal("§c[Donjon] Dimension du Noyau introuvable."));
            return InteractionResult.CONSUME;
        }

        // Teleport on top of the core block.
        sp.teleportTo(coreLevel,
                target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5,
                sp.getYRot(), sp.getXRot());
        sp.sendSystemMessage(Component.literal(
                "§a[Donjon] Vous quittez « " + d.name() + " »."
                + (d.allObjectivesDone() ? " §7(objectifs accomplis ✔)" : " §7(donjon non terminé)")));
        return InteractionResult.CONSUME;
    }
}
