package com.example.dungeonmod.blockentity;

import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A configurable reward chest.
 *
 * <h2>Loot definition</h2>
 * The admin fills a 27-slot "template" container with items. Each slot has a drop
 * chance percentage ({@link #dropChance}). When a player opens the chest, every
 * template item rolls independently against its chance; the winners are given to
 * that player. Loot is therefore <b>per-player</b>.
 *
 * <h2>Lock</h2>
 * If {@link #lockedByObjective} is true, the chest stays locked until the linked
 * dungeon's objective is completed (enforced by the event handler).
 *
 * <h2>Per-run, per-player loot inventory</h2>
 * When a player first opens the chest during a run, their loot is rolled from the
 * template (each item rolls against its %) and stored as <b>their own inventory</b>
 * inside the chest ({@link #playerLoot}). Re-opening shows the same rolled contents,
 * and the items physically stay in the chest until the player takes them. The
 * template/config is never consumed. All player loot inventories are cleared when
 * the dungeon run resets, so everyone re-rolls on the next run.
 */
public class RewardChestBlockEntity extends BlockEntity implements LidBlockEntity {

    public static final int SLOTS = 27;

    // Lid openness for the vanilla chest renderer. We render a closed chest (0).
    @Override
    public float getOpenNess(float partialTicks) {
        return 0.0F;
    }

    private final NonNullList<ItemStack> template = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final double[] dropChance = new double[SLOTS]; // 0.0..100.0 (%), default 100

    @Nullable private UUID dungeonId;
    private boolean lockedByObjective = true;
    // Which objective(s) (by free-text id) unlock this chest. Comma-separated for
    // multiple objectives; the chest unlocks when ALL listed objectives are done.
    // Blank = unlock when ANY objective is done (legacy fallback).
    private String objectiveId = "";
    // Aura visual: 0 = none, 1 = silver (normal), 2 = gold (boss).
    private int auraType = 0;

    // Per-player rolled loot inventory for the current run.
    private final Map<UUID, NonNullList<ItemStack>> playerLoot = new HashMap<>();

    public RewardChestBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.REWARD_CHEST_BE.get(), pos, state);
        java.util.Arrays.fill(dropChance, 100.0);
    }

    /* ---- accessors ---- */
    public NonNullList<ItemStack> template() { return template; }
    public double getDropChance(int slot) { return (slot >= 0 && slot < SLOTS) ? dropChance[slot] : 0; }
    public void setDropChance(int slot, double pct) {
        if (slot >= 0 && slot < SLOTS) {
            // Clamp to [0, 100] and round to 2 decimals.
            double v = Math.max(0.0, Math.min(100.0, pct));
            dropChance[slot] = Math.round(v * 100.0) / 100.0;
            setChanged();
            sync();
        }
    }

    @Nullable public UUID getDungeonId() { return dungeonId; }
    public void setDungeonId(@Nullable UUID id) { this.dungeonId = id; sync(); }

    public boolean isLockedByObjective() { return lockedByObjective; }
    public void setLockedByObjective(boolean v) { this.lockedByObjective = v; sync(); }

    public String getObjectiveId() { return objectiveId; }
    public void setObjectiveId(String id) { this.objectiveId = id == null ? "" : id; sync(); }

    public int getAuraType() { return auraType; }
    public void setAuraType(int t) { this.auraType = Math.max(0, Math.min(2, t)); sync(); }

    /** The objective ids this chest is bound to (split on commas, trimmed, non-empty). */
    public java.util.List<String> objectiveIds() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String s : objectiveId.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    public boolean hasRolled(UUID player) { return playerLoot.containsKey(player); }

    /**
     * Get the player's loot inventory for this run, rolling it the first time.
     * @param random the player's RNG (used only on the first roll)
     */
    public NonNullList<ItemStack> getOrRollLoot(UUID player, net.minecraft.util.RandomSource random) {
        NonNullList<ItemStack> inv = playerLoot.get(player);
        if (inv != null) return inv;
        inv = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack tmpl = template.get(slot);
            if (tmpl.isEmpty()) continue;
            double chance = dropChance[slot];
            if (chance <= 0) continue;
            if (random.nextDouble() * 100.0 < chance) {
                inv.set(slot, tmpl.copy()); // place the won item in the same slot
            }
        }
        playerLoot.put(player, inv);
        setChanged();
        return inv;
    }

    /** Clear all per-player loot (called when the dungeon run resets). */
    public void clearLoot() { playerLoot.clear(); setChanged(); }

    /** Server ticker: emit aura particles around the chest based on auraType. */
    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos,
                                  BlockState state, RewardChestBlockEntity be) {
        if (be.auraType == 0) return;
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        if ((sl.getGameTime() % 8L) != 0L) return; // a few times per second

        // Gold (boss) = honey/gold dust ; Silver (normal) = white end-rod-like dust.
        net.minecraft.core.particles.DustParticleOptions dust = (be.auraType == 2)
                ? new net.minecraft.core.particles.DustParticleOptions(
                        new org.joml.Vector3f(1.0f, 0.84f, 0.0f), 1.0f)   // gold
                : new net.minecraft.core.particles.DustParticleOptions(
                        new org.joml.Vector3f(0.85f, 0.85f, 0.9f), 1.0f); // silver

        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        var rng = sl.random;
        for (int i = 0; i < 4; i++) {
            double ox = (rng.nextDouble() - 0.5) * 1.2;
            double oy = (rng.nextDouble() - 0.2) * 1.0;
            double oz = (rng.nextDouble() - 0.5) * 1.2;
            sl.sendParticles(dust, cx + ox, cy + oy, cz + oz, 1, 0, 0, 0, 0);
        }
    }

    /* ---- preset snapshot (copy/paste) ---- */

    /** Snapshot the full configuration (no per-player loot) into a fresh tag. */
    public CompoundTag snapshotConfig(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        net.minecraft.world.ContainerHelper.saveAllItems(tag, template, registries);
        tag.putLongArray("dropChance", encodeChances());
        tag.putBoolean("lockedByObjective", lockedByObjective);
        tag.putString("objectiveId", objectiveId);
        tag.putInt("auraType", auraType);
        return tag;
    }

    /** Apply a snapshot tag produced by {@link #snapshotConfig}. */
    public void applyConfig(CompoundTag tag, HolderLookup.Provider registries) {
        template.clear();
        net.minecraft.world.ContainerHelper.loadAllItems(tag, template, registries);
        decodeChances(tag.getLongArray("dropChance"));
        lockedByObjective = !tag.contains("lockedByObjective") || tag.getBoolean("lockedByObjective");
        objectiveId = tag.getString("objectiveId");
        auraType = tag.getInt("auraType");
        // A reconfigured chest should re-roll loot for everyone.
        playerLoot.clear();
        setChanged();
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    /* ---- persistence ---- */
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, template, registries);
        tag.putLongArray("dropChance", encodeChances());
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
        tag.putBoolean("lockedByObjective", lockedByObjective);
        tag.putString("objectiveId", objectiveId);
        tag.putInt("auraType", auraType);
        // Per-player rolled loot.
        net.minecraft.nbt.ListTag loots = new net.minecraft.nbt.ListTag();
        for (Map.Entry<UUID, NonNullList<ItemStack>> e : playerLoot.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", e.getKey());
            CompoundTag inv = new CompoundTag();
            ContainerHelper.saveAllItems(inv, e.getValue(), registries);
            entry.put("inv", inv);
            loots.add(entry);
        }
        tag.put("playerLoot", loots);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        template.clear();
        ContainerHelper.loadAllItems(tag, template, registries);
        decodeChances(tag.getLongArray("dropChance"));
        dungeonId = tag.hasUUID("dungeon") ? tag.getUUID("dungeon") : null;
        lockedByObjective = !tag.contains("lockedByObjective") || tag.getBoolean("lockedByObjective");
        objectiveId = tag.getString("objectiveId");
        auraType = tag.getInt("auraType");
        playerLoot.clear();
        net.minecraft.nbt.ListTag loots = tag.getList("playerLoot", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < loots.size(); i++) {
            CompoundTag entry = loots.getCompound(i);
            NonNullList<ItemStack> inv = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(entry.getCompound("inv"), inv, registries);
            playerLoot.put(entry.getUUID("id"), inv);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        // Include template items + chances so the client GUI can display them.
        ContainerHelper.saveAllItems(tag, template, registries);
        tag.putLongArray("dropChance", encodeChances());
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
        tag.putBoolean("lockedByObjective", lockedByObjective);
        tag.putString("objectiveId", objectiveId);
        tag.putInt("auraType", auraType);
        return tag;
    }

    /* ---- chance (double[]) NBT encoding helpers ---- */
    private long[] encodeChances() {
        long[] out = new long[SLOTS];
        for (int i = 0; i < SLOTS; i++) out[i] = Double.doubleToRawLongBits(dropChance[i]);
        return out;
    }

    private void decodeChances(long[] arr) {
        for (int i = 0; i < SLOTS; i++) {
            dropChance[i] = (arr != null && i < arr.length) ? Double.longBitsToDouble(arr[i]) : 100.0;
        }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
