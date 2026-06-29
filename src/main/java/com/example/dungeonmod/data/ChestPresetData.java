package com.example.dungeonmod.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Global, server-wide saved reward-chest presets ("copy/paste" templates).
 *
 * <p>Each preset is stored as a raw NBT snapshot of a chest's configuration
 * (template items, drop chances, lock flag, objective ids, aura). Presets are
 * keyed by a free-text name and shared by all admins.
 */
public class ChestPresetData extends SavedData {

    private static final String NAME = "dungeonmod_chest_presets";

    /** name -> snapshot tag */
    private final Map<String, CompoundTag> presets = new LinkedHashMap<>();

    public static ChestPresetData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(ChestPresetData::new, ChestPresetData::load), NAME);
    }

    public List<String> names() { return new ArrayList<>(presets.keySet()); }

    public boolean exists(String name) { return presets.containsKey(name.toLowerCase()); }

    public void put(String name, CompoundTag snapshot) {
        presets.put(name.toLowerCase(), snapshot);
        setDirty();
    }

    public CompoundTag get(String name) { return presets.get(name.toLowerCase()); }

    public boolean delete(String name) {
        boolean r = presets.remove(name.toLowerCase()) != null;
        if (r) setDirty();
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<String, CompoundTag> e : presets.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", e.getKey());
            entry.put("data", e.getValue());
            list.add(entry);
        }
        tag.put("presets", list);
        return tag;
    }

    public static ChestPresetData load(CompoundTag tag, HolderLookup.Provider registries) {
        ChestPresetData d = new ChestPresetData();
        ListTag list = tag.getList("presets", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            d.presets.put(entry.getString("name"), entry.getCompound("data"));
        }
        return d;
    }
}
