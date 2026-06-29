package com.example.dungeonmod.data;

import com.example.dungeonmod.region.Dungeon;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Persistent storage of all dungeon templates + their run state. */
public class DungeonData extends SavedData {

    private static final String NAME = "dungeonmod_dungeons";

    private final Map<UUID, Dungeon> dungeons = new HashMap<>();

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DungeonData::new, DungeonData::load), NAME);
    }

    public void add(Dungeon d) { dungeons.put(d.id(), d); setDirty(); }
    public void remove(UUID id) { if (dungeons.remove(id) != null) setDirty(); }

    @Nullable public Dungeon byId(UUID id) { return dungeons.get(id); }

    @Nullable public Dungeon byName(String name) {
        for (Dungeon d : dungeons.values()) {
            if (d.name() != null && d.name().equalsIgnoreCase(name)) return d;
        }
        return null;
    }

    public Collection<Dungeon> all() { return dungeons.values(); }

    @Nullable public Dungeon at(ResourceKey<Level> dim, BlockPos pos) {
        for (Dungeon d : dungeons.values()) {
            if (d.contains(dim, pos)) return d;
        }
        return null;
    }

    public void markDirty() { setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Dungeon d : dungeons.values()) list.add(d.save());
        tag.put("dungeons", list);
        return tag;
    }

    public static DungeonData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        DungeonData data = new DungeonData();
        ListTag list = tag.getList("dungeons", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Dungeon d = Dungeon.load(list.getCompound(i));
            data.dungeons.put(d.id(), d);
        }
        return data;
    }
}
