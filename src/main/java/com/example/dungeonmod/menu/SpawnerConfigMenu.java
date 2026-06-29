package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity;
import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Control-panel menu for the Dungeon Spawner (no item slots). All config is read
 * live from the block entity (kept synced) — the GUI sends payloads to mutate it.
 */
public class SpawnerConfigMenu extends AbstractContainerMenu {

    private final ContainerLevelAccess access;
    private final BlockPos pos;
    @org.jetbrains.annotations.Nullable
    private final DungeonSpawnerBlockEntity be;
    /** EasyNPC "world" preset names available on the server (sent to the client). */
    public final java.util.List<String> npcPresets = new java.util.ArrayList<>();

    public SpawnerConfigMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos());
        int n = buf.readVarInt();
        for (int i = 0; i < n; i++) npcPresets.add(buf.readUtf());
    }

    public SpawnerConfigMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.SPAWNER_MENU.get(), id);
        this.pos = pos;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        BlockEntity blockEntity = inv.player.level().getBlockEntity(pos);
        this.be = (blockEntity instanceof DungeonSpawnerBlockEntity s) ? s : null;
    }

    public BlockPos getPos() { return pos; }

    /* ---- live config readers (synced from the BE) ---- */
    public java.util.List<String> getMobs() {
        return be != null ? new java.util.ArrayList<>(be.mobs()) : java.util.List.of();
    }
    public int getMobsPerWave() { return be != null ? be.mobsPerWave() : 3; }
    public int getWaveCount() { return be != null ? be.waveCount() : 5; }
    public int getWaveIntervalTicks() { return be != null ? be.waveIntervalTicks() : 200; }
    public double getSpawnRange() { return be != null ? be.spawnRange() : 4.0; }
    public boolean isLinked() { return be != null && be.getDungeonId() != null; }

    @Override
    public net.minecraft.world.item.ItemStack quickMoveStack(Player player, int index) {
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((lvl, p) ->
                lvl.getBlockEntity(p) instanceof DungeonSpawnerBlockEntity, true);
    }
}
