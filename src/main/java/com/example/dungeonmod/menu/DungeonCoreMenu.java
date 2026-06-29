package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.registry.ModRegistries;
import com.example.dungeonmod.service.DungeonService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Control-panel menu for the Dungeon Core (no item slots).
 *
 * Button ids:
 *   ADMIN: 10 = link selection, 11 = set entrance (look), 12 = add reward chest (look),
 *          13 = cycle objective type, 14 = reset run, 15 = clear reward chests
 *   PLAYER: 0 = start/enter run
 */
public class DungeonCoreMenu extends AbstractContainerMenu {

    public static final int BTN_START = 0;
    public static final int BTN_LINK = 10;
    public static final int BTN_ENTRANCE = 11;
    public static final int BTN_ADD_CHEST = 12;
    public static final int BTN_CYCLE_OBJ = 13;
    public static final int BTN_RESET = 14;
    public static final int BTN_CLEAR_CHESTS = 15;
    public static final int BTN_EDIT_OBJECTIVES = 16;
    public static final int BTN_CONFIG = 17;
    public static final int BTN_DELETE = 18;
    // Party (group) buttons — available to everyone.
    public static final int BTN_PARTY_CREATE = 20;
    public static final int BTN_PARTY_LEAVE = 21;
    public static final int BTN_PARTY_ACCEPT = 22;

    private final ContainerLevelAccess access;
    private final BlockPos pos;
    @Nullable private final UUID dungeonId;

    public BlockPos getCorePos() { return pos; }

    // Display info (both sides)
    public final boolean viewerIsAdmin;
    public final boolean linked;
    public final String dungeonName;
    public final String statusText;
    public final String objectiveText;
    public final int rewardChestCount;
    public final String partyText;
    public final String cooldownText;

    /** Server constructor. */
    public DungeonCoreMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.DUNGEON_CORE_MENU.get(), id);
        this.pos = pos;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);

        UUID did = null;
        boolean admin = false, isLinked = false;
        String name = "—", status = "Non lié", obj = "—";
        int chests = 0;
        String party = "§7Solo";
        String cooldown = "";

        if (inv.player instanceof ServerPlayer sp) {
            admin = sp.hasPermissions(2);
            party = com.example.dungeonmod.service.PartyManager.describe(sp.getServer(), sp.getUUID());
            BlockEntity be = sp.level().getBlockEntity(pos);
            did = (be instanceof DungeonCoreBlockEntity core) ? core.getDungeonId() : null;
            if (did != null) {
                Dungeon d = DungeonData.get(sp.serverLevel().getServer()).byId(did);
                if (d != null) {
                    isLinked = true;
                    name = d.name();
                    chests = d.rewardChests().size();
                    obj = DungeonService.objectiveText(d);
                    status = DungeonService.statusText(d);
                    // Cooldown of the viewing player's own instance, resolved by UUID.
                    cooldown = com.example.dungeonmod.instance.ActiveInstanceManager
                            .cooldownText(sp.getServer(), sp.getUUID());
                } else {
                    did = null;
                }
            }
        }

        this.dungeonId = did;
        this.viewerIsAdmin = admin;
        this.linked = isLinked;
        this.dungeonName = name;
        this.statusText = status;
        this.objectiveText = obj;
        this.rewardChestCount = chests;
        this.partyText = party;
        this.cooldownText = cooldown;
    }

    /** Client constructor. */
    public DungeonCoreMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        super(ModRegistries.DUNGEON_CORE_MENU.get(), id);
        this.pos = buf.readBlockPos();
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        this.viewerIsAdmin = buf.readBoolean();
        this.linked = buf.readBoolean();
        this.dungeonName = buf.readUtf();
        this.statusText = buf.readUtf();
        this.objectiveText = buf.readUtf();
        this.rewardChestCount = buf.readVarInt();
        this.partyText = buf.readUtf();
        this.cooldownText = buf.readUtf();
        this.dungeonId = null; // not needed client-side; server resolves from the block
    }

    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(viewerIsAdmin);
        buf.writeBoolean(linked);
        buf.writeUtf(dungeonName);
        buf.writeUtf(statusText);
        buf.writeUtf(objectiveText);
        buf.writeVarInt(rewardChestCount);
        buf.writeUtf(partyText);
        buf.writeUtf(cooldownText);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (!(player instanceof ServerPlayer sp)) return false;
        String result = DungeonService.handleCoreButton(sp, pos, buttonId);
        if (result != null) sp.sendSystemMessage(Component.literal(result));
        return true;
    }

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
