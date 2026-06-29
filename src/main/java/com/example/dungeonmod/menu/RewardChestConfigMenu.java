package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Loot-template config GUI: a 27-slot grid mirroring the reward chest's template,
 * plus the player's inventory. Items placed here define the possible loot.
 * Drop chances default to 100% and are tuned via {@code /dungeon chestchance}.
 */
public class RewardChestConfigMenu extends AbstractContainerMenu {

    private final Container template;
    @org.jetbrains.annotations.Nullable
    private final RewardChestBlockEntity be;
    private final BlockPos pos;
    private boolean ready = false; // gates write-back until the container is populated
    /** Names of saved global presets (sent to the client for the dropdown/list). */
    public final java.util.List<String> presetNames = new java.util.ArrayList<>();

    public RewardChestConfigMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos());
        int n = buf.readVarInt();
        for (int i = 0; i < n; i++) presetNames.add(buf.readUtf());
    }

    public RewardChestConfigMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.REWARD_CHEST_MENU.get(), id);
        this.pos = pos;

        BlockEntity blockEntity = inv.player.level().getBlockEntity(pos);
        this.be = (blockEntity instanceof RewardChestBlockEntity rc) ? rc : null;

        // Back the menu by a SimpleContainer synced to the BE's template.
        // 'ready' suppresses write-back during the initial population (otherwise each
        // setItem() would copy a half-filled container over the template, wiping it).
        this.template = new SimpleContainer(RewardChestBlockEntity.SLOTS) {
            @Override public void setChanged() {
                super.setChanged();
                if (ready && be != null) {
                    for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) {
                        be.template().set(i, this.getItem(i));
                    }
                    be.setChanged();
                }
            }
        };
        if (be != null) {
            for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) {
                template.setItem(i, be.template().get(i).copy());
            }
        }
        this.ready = true; // populated → interactions now write back to the BE

        // 27 template slots (3 rows x 9).
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(template, col + row * 9, 8 + col * 18, 18 + row * 18));
            }
        }
        // Player inventory (pushed down to leave room for the config controls).
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 130 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inv, col, 8 + col * 18, 188));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int tmplEnd = RewardChestBlockEntity.SLOTS;
            if (index < tmplEnd) {
                if (!this.moveItemStackTo(stack, tmplEnd, this.slots.size(), true)) return ItemStack.EMPTY;
            } else {
                if (!this.moveItemStackTo(stack, 0, tmplEnd, false)) return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        }
        return result;
    }

    public BlockPos getPos() { return pos; }

    /** Drop chance of a template slot (client reads from the synced block entity). */
    public double getDropChance(int slot) {
        return be != null ? be.getDropChance(slot) : 100.0;
    }

    /** Whether the chest is locked by the dungeon objective (synced from the block entity). */
    public boolean isLockedByObjective() {
        return be != null && be.isLockedByObjective();
    }

    /** The objective id this chest is bound to (synced from the block entity). */
    public String getObjectiveId() {
        return be != null ? be.getObjectiveId() : "";
    }

    public int getAuraType() {
        return be != null ? be.getAuraType() : 0;
    }

    @Override
    public boolean stillValid(Player player) {
        if (be == null) return false;
        var p = player.position();
        return be.getBlockPos().distToCenterSqr(p.x, p.y, p.z) < 64.0;
    }
}
