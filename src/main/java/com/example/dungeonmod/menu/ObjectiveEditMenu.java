package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.Objective;
import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin panel for editing a dungeon's name/description and its list of objectives.
 * No item slots — the objective data is serialised into the open-menu buffer so the
 * client screen can render it; mutations are sent back via payloads.
 */
public class ObjectiveEditMenu extends AbstractContainerMenu {

    /** A lightweight client-side snapshot of one objective row. */
    public static final class Row {
        public final String id, desc, type, target;
        public final int count;
        public final boolean done;
        public Row(String id, String desc, String type, String target, int count, boolean done) {
            this.id = id; this.desc = desc; this.type = type; this.target = target;
            this.count = count; this.done = done;
        }
    }

    private final ContainerLevelAccess access;
    private final BlockPos pos;

    // Synced display data.
    public final String dungeonName;
    public final String dungeonDesc;
    public final boolean linked;
    public final List<Row> rows = new ArrayList<>();

    /** Server constructor. */
    public ObjectiveEditMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.OBJECTIVE_MENU.get(), id);
        this.pos = pos;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);

        String name = "—", desc = "";
        boolean isLinked = false;
        if (inv.player instanceof ServerPlayer sp) {
            BlockEntity be = sp.level().getBlockEntity(pos);
            if (be instanceof DungeonCoreBlockEntity core && core.getDungeonId() != null) {
                Dungeon d = DungeonData.get(sp.getServer()).byId(core.getDungeonId());
                if (d != null) {
                    isLinked = true;
                    name = d.name();
                    desc = d.description();
                    for (Objective o : d.objectives()) {
                        rows.add(new Row(o.id(), o.description(), o.type().name(), o.target(), o.count(), o.done()));
                    }
                }
            }
        }
        this.dungeonName = name;
        this.dungeonDesc = desc;
        this.linked = isLinked;
    }

    /** Client constructor. */
    public ObjectiveEditMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        super(ModRegistries.OBJECTIVE_MENU.get(), id);
        this.pos = buf.readBlockPos();
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        this.linked = buf.readBoolean();
        this.dungeonName = buf.readUtf();
        this.dungeonDesc = buf.readUtf();
        int n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            String oid = buf.readUtf();
            String odesc = buf.readUtf();
            String otype = buf.readUtf();
            String otarget = buf.readUtf();
            int ocount = buf.readVarInt();
            boolean odone = buf.readBoolean();
            rows.add(new Row(oid, odesc, otype, otarget, ocount, odone));
        }
    }

    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(linked);
        buf.writeUtf(dungeonName);
        buf.writeUtf(dungeonDesc);
        buf.writeVarInt(rows.size());
        for (Row r : rows) {
            buf.writeUtf(r.id);
            buf.writeUtf(r.desc);
            buf.writeUtf(r.type);
            buf.writeUtf(r.target);
            buf.writeVarInt(r.count);
            buf.writeBoolean(r.done);
        }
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
