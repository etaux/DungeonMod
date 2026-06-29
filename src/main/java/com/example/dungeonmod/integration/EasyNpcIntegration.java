package com.example.dungeonmod.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Soft integration with the <b>Easy NPC</b> mod (optional).
 *
 * <p>We list EasyNPC "world" presets by scanning the world save folder for
 * {@code *.npc.snbt} / {@code *.npc.nbt} files, and spawn a chosen one with the
 * mod's command: {@code /easy_npc preset import world <relativePath> <x> <y> <z>}.
 *
 * <p>Everything is reflection-free and dependency-free: if Easy NPC is not
 * installed, {@link #isAvailable()} returns false and spawning is a no-op.
 */
public final class EasyNpcIntegration {
    private EasyNpcIntegration() {}

    public static final String MODID = "easy_npc";

    public static boolean isAvailable() {
        return ModList.get() != null && ModList.get().isLoaded(MODID);
    }

    /**
     * Find EasyNPC "world" preset files under the world save directory.
     * Returns preset names (file names without the {@code .npc.snbt/.npc.nbt} suffix),
     * sorted. Empty if none / Easy NPC missing.
     */
    public static List<String> listWorldPresets(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        if (!isAvailable()) return out;
        Path worldRoot = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        // EasyNPC stores world presets under the world folder; scan a few likely roots.
        List<Path> roots = new ArrayList<>();
        roots.add(worldRoot.resolve("easy_npc"));
        roots.add(worldRoot.resolve("data").resolve("easy_npc"));
        roots.add(worldRoot); // fallback: scan the whole world (bounded by extension filter)
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        for (Path root : roots) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> stream = Files.walk(root, 8)) {
                stream.filter(Files::isRegularFile).forEach(p -> {
                    String fn = p.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (fn.endsWith(".npc.snbt") || fn.endsWith(".npc.nbt")) {
                        names.add(stripExt(p.getFileName().toString()));
                    }
                });
            } catch (IOException ignored) {}
            if (!names.isEmpty()) break; // first root with results wins
        }
        out.addAll(names);
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private static String stripExt(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".npc.snbt")) return fileName.substring(0, fileName.length() - ".npc.snbt".length());
        if (lower.endsWith(".npc.nbt")) return fileName.substring(0, fileName.length() - ".npc.nbt".length());
        return fileName;
    }

    /**
     * Spawn an EasyNPC "world" preset at a position by reading its NBT file directly
     * and spawning the entity (no command needed → reliable across versions).
     * @return true if an entity was spawned.
     */
    public static boolean spawnWorldPreset(ServerLevel level, BlockPos pos, String presetName) {
        if (!isAvailable()) return false;
        MinecraftServer server = level.getServer();
        if (server == null) return false;

        Path file = findPresetFile(server, presetName);
        if (file == null) {
            com.example.dungeonmod.DungeonMod.LOGGER.warn(
                    "[DungeonMod] EasyNPC preset introuvable sur le disque : {}", presetName);
            return false;
        }

        net.minecraft.nbt.CompoundTag tag = readPresetTag(file);
        if (tag == null) {
            com.example.dungeonmod.DungeonMod.LOGGER.warn(
                    "[DungeonMod] Impossible de lire le preset EasyNPC : {}", file);
            return false;
        }

        // EasyNPC presets store the full entity NBT, including the entity id
        // (e.g. "easy_npc:humanoid"). Some formats wrap it under "Entity"/"data".
        net.minecraft.nbt.CompoundTag entityTag = tag;
        if (!tag.contains("id") && tag.contains("Entity")) entityTag = tag.getCompound("Entity");
        else if (!tag.contains("id") && tag.contains("data")) entityTag = tag.getCompound("data");
        String entityId = entityTag.getString("id");
        if (entityId.isEmpty()) {
            com.example.dungeonmod.DungeonMod.LOGGER.warn(
                    "[DungeonMod] Preset EasyNPC sans 'id' d'entité (clés: {}) : {}", tag.getAllKeys(), file);
            return false;
        }
        java.util.Optional<net.minecraft.world.entity.EntityType<?>> typeOpt =
                net.minecraft.world.entity.EntityType.byString(entityId);
        if (typeOpt.isEmpty()) {
            com.example.dungeonmod.DungeonMod.LOGGER.warn(
                    "[DungeonMod] Type d'entité EasyNPC inconnu : {}", entityId);
            return false;
        }

        try {
            net.minecraft.world.entity.Entity e = typeOpt.get().create(level);
            if (e == null) return false;
            // Load the preset NBT, then (re)position freshly to the spawn point.
            e.load(entityTag);
            e.setUUID(java.util.UUID.randomUUID()); // unique per spawn (presets share a UUID)
            e.moveTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    level.random.nextFloat() * 360.0F, 0.0F);
            if (e instanceof net.minecraft.world.entity.Mob mob) {
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos),
                        net.minecraft.world.entity.MobSpawnType.SPAWNER, null);
            }
            level.addFreshEntity(e);
            return true;
        } catch (Exception ex) {
            com.example.dungeonmod.DungeonMod.LOGGER.warn(
                    "[DungeonMod] Échec du spawn du NPC EasyNPC '{}': {}", presetName, ex.toString());
            return false;
        }
    }

    /** Read a preset CompoundTag from a .npc.nbt (binary) or .npc.snbt (text) file. */
    @org.jetbrains.annotations.Nullable
    private static net.minecraft.nbt.CompoundTag readPresetTag(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".snbt")) {
                String text = Files.readString(file);
                return net.minecraft.nbt.TagParser.parseTag(text);
            } else {
                // Binary NBT (gzip).
                return net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            }
        } catch (Exception e) {
            // Try the other reader as a fallback.
            try {
                return net.minecraft.nbt.NbtIo.read(file);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    /** Locate the actual preset file on disk for a preset name. */
    @org.jetbrains.annotations.Nullable
    private static Path findPresetFile(MinecraftServer server, String presetName) {
        Path worldRoot = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        List<Path> roots = new ArrayList<>();
        roots.add(worldRoot.resolve("easy_npc"));
        roots.add(worldRoot.resolve("data").resolve("easy_npc"));
        roots.add(worldRoot);
        for (Path root : roots) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> stream = Files.walk(root, 8)) {
                java.util.Optional<Path> match = stream.filter(Files::isRegularFile)
                        .filter(p -> {
                            String fn = p.getFileName().toString();
                            return stripExt(fn).equalsIgnoreCase(presetName)
                                    && (fn.toLowerCase(Locale.ROOT).endsWith(".npc.snbt")
                                        || fn.toLowerCase(Locale.ROOT).endsWith(".npc.nbt"));
                        })
                        .findFirst();
                if (match.isPresent()) return match.get();
            } catch (IOException ignored) {}
        }
        return null;
    }

    /** True if a spawner entry refers to an EasyNPC preset (prefix "npc:"). */
    public static boolean isNpcEntry(String entry) {
        return entry != null && entry.startsWith("npc:");
    }

    /** The preset name from an "npc:<name>" entry. */
    public static String presetNameOf(String entry) {
        return isNpcEntry(entry) ? entry.substring("npc:".length()) : entry;
    }

    /** Build a spawner entry id for a preset name. */
    public static String entryFor(String presetName) {
        return "npc:" + presetName;
    }
}
