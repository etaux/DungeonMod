package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.registry.ModRegistries;
import com.example.dungeonmod.service.InstanceManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Admin panel for per-dungeon configuration (resolved from the core block).
 * Carries the dungeon's current/effective settings to the client for editing.
 * No item slots.
 */
public class DungeonConfigMenu extends AbstractContainerMenu {

    private final ContainerLevelAccess access;
    private final BlockPos pos;

    public final boolean linked;
    public final String dungeonName;
    // Raw per-dungeon overrides (-1 = use server default).
    public final int cooldownHours;     // resetCooldownHours
    public final int relockOverride;    // -1/0/1
    public final int maxRunSeconds;     // -1 = default
    public final int maxGroupSize;      // -1 = default
    public final boolean instanced;     // copy-into-instances mode
    // Effective (resolved) values for display hints.
    public final int effCooldownHours;
    public final boolean effRelock;
    public final int effMaxRunSeconds;
    public final int effMaxGroupSize;

    /** Server constructor. */
    public DungeonConfigMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.DUNGEON_CONFIG_MENU.get(), id);
        this.pos = pos;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);

        boolean isLinked = false;
        String name = "—";
        int cd = -1, relock = -1, maxRun = -1, maxGroup = -1;
        int eCd = 24; boolean eRelock = true; int eMax = 3600; int eGroup = 4;
        boolean inst = false;

        if (inv.player instanceof ServerPlayer sp) {
            BlockEntity be = sp.level().getBlockEntity(pos);
            if (be instanceof DungeonCoreBlockEntity core && core.getDungeonId() != null) {
                Dungeon d = DungeonData.get(sp.getServer()).byId(core.getDungeonId());
                if (d != null) {
                    isLinked = true;
                    name = d.name();
                    cd = d.resetCooldownHours();
                    relock = d.relockOnResetOverride();
                    maxRun = d.maxRunSecondsOverride();
                    maxGroup = d.maxGroupSizeOverride();
                    inst = d.instanced();
                    eCd = InstanceManager.effectiveCooldownHours(d);
                    eRelock = InstanceManager.effectiveRelock(d);
                    eMax = InstanceManager.effectiveMaxRunSeconds(d);
                    eGroup = InstanceManager.effectiveMaxGroupSize(d);
                }
            }
        }
        this.linked = isLinked;
        this.dungeonName = name;
        this.cooldownHours = cd;
        this.relockOverride = relock;
        this.maxRunSeconds = maxRun;
        this.maxGroupSize = maxGroup;
        this.instanced = inst;
        this.effCooldownHours = eCd;
        this.effRelock = eRelock;
        this.effMaxRunSeconds = eMax;
        this.effMaxGroupSize = eGroup;
    }

    /** Client constructor. */
    public DungeonConfigMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        super(ModRegistries.DUNGEON_CONFIG_MENU.get(), id);
        this.pos = buf.readBlockPos();
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        this.linked = buf.readBoolean();
        this.dungeonName = buf.readUtf();
        this.cooldownHours = buf.readVarInt() - 1;   // shift to allow -1
        this.relockOverride = buf.readVarInt() - 1;
        this.maxRunSeconds = buf.readInt();
        this.maxGroupSize = buf.readInt();
        this.instanced = buf.readBoolean();
        this.effCooldownHours = buf.readVarInt();
        this.effRelock = buf.readBoolean();
        this.effMaxRunSeconds = buf.readVarInt();
        this.effMaxGroupSize = buf.readVarInt();
    }

    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(linked);
        buf.writeUtf(dungeonName);
        buf.writeVarInt(cooldownHours + 1); // +1 so -1 stays non-negative for VarInt
        buf.writeVarInt(relockOverride + 1);
        buf.writeInt(maxRunSeconds);
        buf.writeInt(maxGroupSize);
        buf.writeBoolean(instanced);
        buf.writeVarInt(effCooldownHours);
        buf.writeBoolean(effRelock);
        buf.writeVarInt(effMaxRunSeconds);
        buf.writeVarInt(effMaxGroupSize);
    }

    public BlockPos getPos() { return pos; }

    @Override
    public net.minecraft.world.item.ItemStack quickMoveStack(Player player, int index) {
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((lvl, p) ->
                lvl.getBlockEntity(p) instanceof DungeonCoreBlockEntity, true);
    }
}
