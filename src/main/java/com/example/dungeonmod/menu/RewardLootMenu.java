package com.example.dungeonmod.menu;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * The per-player loot view of a reward chest. Shows the player's rolled loot (27
 * slots). Items the player takes are removed from their stored loot inventory, so
 * the loot "stays in the chest" until taken and is unique to each player.
 */
public class RewardLootMenu extends AbstractContainerMenu {

    private final Container loot;
    @Nullable private final RewardChestBlockEntity be;
    @Nullable private final UUID owner;
    private boolean ready = false; // becomes true after initial population (gates write-back)

    public RewardLootMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos());
    }

    public RewardLootMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.REWARD_LOOT_MENU.get(), id);

        BlockEntity blockEntity = inv.player.level().getBlockEntity(pos);
        this.be = (blockEntity instanceof RewardChestBlockEntity rc) ? rc : null;
        this.owner = inv.player.getUUID();

        boolean serverSide = !inv.player.level().isClientSide();

        // Roll/read the player's loot only on the server; the client mirrors via slot sync.
        NonNullList<ItemStack> backing;
        if (be != null && serverSide) {
            backing = be.getOrRollLoot(owner, inv.player.getRandom());
        } else {
            backing = NonNullList.withSize(RewardChestBlockEntity.SLOTS, ItemStack.EMPTY);
        }

        // Suppress write-back while we populate the container (otherwise each setItem()
        // would copy a half-filled container over the stored loot, wiping it).
        this.loot = new SimpleContainer(RewardChestBlockEntity.SLOTS) {
            @Override public void setChanged() {
                super.setChanged();
                if (ready && be != null && owner != null && serverSide) {
                    NonNullList<ItemStack> stored = be.getOrRollLoot(owner, inv.player.getRandom());
                    for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) {
                        stored.set(i, this.getItem(i));
                    }
                    be.setChanged();
                }
            }
        };
        for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) {
            loot.setItem(i, backing.get(i).copy());
        }
        this.ready = true; // now interactions write back normally

        // 27 loot slots.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(loot, col + row * 9, 8 + col * 18, 18 + row * 18));
            }
        }
        // Player inventory.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 86 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inv, col, 8 + col * 18, 144));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int lootEnd = RewardChestBlockEntity.SLOTS;
            if (index < lootEnd) {
                // Loot -> player inventory.
                if (!this.moveItemStackTo(stack, lootEnd, this.slots.size(), true)) return ItemStack.EMPTY;
            } else {
                // Player inventory -> NOT back into loot (loot is read-only output).
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        if (be == null) return false;
        var p = player.position();
        return be.getBlockPos().distToCenterSqr(p.x, p.y, p.z) < 64.0;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Persist remaining loot back to the BE (server side only).
        if (be != null && owner != null && !player.level().isClientSide()) {
            NonNullList<ItemStack> stored = be.getOrRollLoot(owner, player.getRandom());
            for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) stored.set(i, loot.getItem(i));
            be.setChanged();
        }
    }
}
