package com.example.dungeonmod.blockentity;

import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A configurable dungeon spawner.
 *
 * <h2>Config (admin GUI)</h2>
 * <ul>
 *   <li>{@code mobs} — list of entity ids to spawn (one is picked at random per mob);</li>
 *   <li>{@code mobsPerWave} — how many mobs spawn at once per wave;</li>
 *   <li>{@code waveCount} — number of waves (0 = infinite while the run is active);</li>
 *   <li>{@code waveIntervalTicks} — delay between waves.</li>
 * </ul>
 *
 * <h2>Runtime</h2>
 * The spawner only spawns while the dungeon is <b>active</b> (its run is started).
 * It tracks the current wave and a per-wave countdown. When linked to a dungeon
 * it is registered in {@link com.example.dungeonmod.region.Dungeon#spawners()} so
 * it persists/resets with the dungeon.
 */
public class DungeonSpawnerBlockEntity extends BlockEntity {

    private final List<String> mobs = new ArrayList<>();
    private int mobsPerWave = 3;
    private int waveCount = 5;            // 0 = infinite
    private int waveIntervalTicks = 200;  // 10 s
    private double spawnRange = 4.0;       // horizontal spread radius

    @Nullable private UUID dungeonId;

    // ---- runtime ----
    private boolean active = false;       // true while the dungeon run is going
    private int wavesDone = 0;
    private int cooldown = 0;             // ticks until the next wave

    public DungeonSpawnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.DUNGEON_SPAWNER_BE.get(), pos, state);
        mobs.add("minecraft:zombie");
    }

    /* ---- config accessors ---- */
    public List<String> mobs() { return mobs; }
    public void addMob(String id) {
        if (id != null && !id.isBlank() && !mobs.contains(id)) { mobs.add(id); sync(); }
    }
    public void removeMob(String id) { if (mobs.remove(id)) sync(); }
    public void clearMobs() { mobs.clear(); sync(); }

    public int mobsPerWave() { return mobsPerWave; }
    public void setMobsPerWave(int v) { this.mobsPerWave = Math.max(1, Math.min(50, v)); sync(); }

    public int waveCount() { return waveCount; }
    public void setWaveCount(int v) { this.waveCount = Math.max(0, Math.min(1000, v)); sync(); }

    public int waveIntervalTicks() { return waveIntervalTicks; }
    public void setWaveIntervalTicks(int v) { this.waveIntervalTicks = Math.max(20, Math.min(20 * 600, v)); sync(); }

    public double spawnRange() { return spawnRange; }
    public void setSpawnRange(double v) { this.spawnRange = Math.max(0.0, Math.min(16.0, v)); sync(); }

    @Nullable public UUID getDungeonId() { return dungeonId; }
    public void setDungeonId(@Nullable UUID id) { this.dungeonId = id; sync(); }

    /* ---- runtime control ---- */
    public boolean isActive() { return active; }

    /** Begin spawning waves (called when the dungeon run starts). */
    public void startWaves() {
        this.active = true;
        this.wavesDone = 0;
        this.cooldown = 0; // first wave spawns immediately on the next tick
        setChanged();
    }

    /** Stop spawning and reset wave progress (called on dungeon reset). */
    public void stopWaves() {
        this.active = false;
        this.wavesDone = 0;
        this.cooldown = 0;
        setChanged();
    }

    public int wavesDone() { return wavesDone; }

    /** Server tick: handles wave timing and spawning. Called from the block ticker. */
    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos,
                                  BlockState state, DungeonSpawnerBlockEntity be) {
        if (level.isClientSide() || !(level instanceof ServerLevel server)) return;
        if (!be.active) return;
        if (be.mobs.isEmpty()) return;

        // Finished all waves?
        if (be.waveCount > 0 && be.wavesDone >= be.waveCount) {
            be.active = false;
            be.setChanged();
            return;
        }

        if (be.cooldown > 0) { be.cooldown--; return; }

        be.spawnWave(server, pos);
        be.wavesDone++;
        be.cooldown = be.waveIntervalTicks;
        be.setChanged();
    }

    private void spawnWave(ServerLevel server, BlockPos pos) {
        var rng = server.random;
        for (int i = 0; i < mobsPerWave; i++) {
            String id = mobs.get(rng.nextInt(mobs.size()));

            double dx = (rng.nextDouble() - 0.5) * 2.0 * spawnRange;
            double dz = (rng.nextDouble() - 0.5) * 2.0 * spawnRange;
            double x = pos.getX() + 0.5 + dx;
            double y = pos.getY() + 1.0;
            double z = pos.getZ() + 0.5 + dz;

            // EasyNPC preset entry ("npc:<name>") → spawn via the EasyNPC integration.
            if (com.example.dungeonmod.integration.EasyNpcIntegration.isNpcEntry(id)) {
                String preset = com.example.dungeonmod.integration.EasyNpcIntegration.presetNameOf(id);
                com.example.dungeonmod.integration.EasyNpcIntegration.spawnWorldPreset(
                        server, BlockPos.containing(x, y, z), preset);
                continue;
            }

            // Vanilla / modded entity id.
            Optional<EntityType<?>> typeOpt = EntityType.byString(id);
            if (typeOpt.isEmpty()) continue;
            EntityType<?> type = typeOpt.get();

            Entity e = type.create(server);
            if (e == null) continue;
            e.moveTo(x, y, z, rng.nextFloat() * 360.0F, 0.0F);
            if (e instanceof net.minecraft.world.entity.Mob mob) {
                mob.finalizeSpawn(server, server.getCurrentDifficultyAt(BlockPos.containing(x, y, z)),
                        MobSpawnType.SPAWNER, null);
            }
            server.addFreshEntity(e);
        }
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
        ListTag list = new ListTag();
        for (String m : mobs) {
            CompoundTag e = new CompoundTag();
            e.putString("id", m);
            list.add(e);
        }
        tag.put("mobs", list);
        tag.putInt("mobsPerWave", mobsPerWave);
        tag.putInt("waveCount", waveCount);
        tag.putInt("waveIntervalTicks", waveIntervalTicks);
        tag.putDouble("spawnRange", spawnRange);
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
        tag.putBoolean("active", active);
        tag.putInt("wavesDone", wavesDone);
        tag.putInt("cooldown", cooldown);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mobs.clear();
        ListTag list = tag.getList("mobs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            String id = list.getCompound(i).getString("id");
            if (!id.isBlank()) mobs.add(id);
        }
        mobsPerWave = tag.contains("mobsPerWave") ? tag.getInt("mobsPerWave") : 3;
        waveCount = tag.contains("waveCount") ? tag.getInt("waveCount") : 5;
        waveIntervalTicks = tag.contains("waveIntervalTicks") ? tag.getInt("waveIntervalTicks") : 200;
        spawnRange = tag.contains("spawnRange") ? tag.getDouble("spawnRange") : 4.0;
        dungeonId = tag.hasUUID("dungeon") ? tag.getUUID("dungeon") : null;
        active = tag.getBoolean("active");
        wavesDone = tag.getInt("wavesDone");
        cooldown = tag.getInt("cooldown");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        ListTag list = new ListTag();
        for (String m : mobs) {
            CompoundTag e = new CompoundTag();
            e.putString("id", m);
            list.add(e);
        }
        tag.put("mobs", list);
        tag.putInt("mobsPerWave", mobsPerWave);
        tag.putInt("waveCount", waveCount);
        tag.putInt("waveIntervalTicks", waveIntervalTicks);
        tag.putDouble("spawnRange", spawnRange);
        tag.putBoolean("active", active);
        tag.putInt("wavesDone", wavesDone);
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
        return tag;
    }

    /** Validate a mob id against the registry. */
    public static boolean isValidMob(String id) {
        // EasyNPC preset entries ("npc:<name>") are always accepted.
        if (com.example.dungeonmod.integration.EasyNpcIntegration.isNpcEntry(id)) return true;
        try {
            return BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(id));
        } catch (Exception e) {
            return false;
        }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
