package com.example.dungeonmod.region;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * In-memory per-admin corner selection (pos1 / pos2) used to define a dungeon box.
 */
public final class WandSelection {
    private WandSelection() {}

    private record Pair(@Nullable BlockPos a, @Nullable BlockPos b) {}

    private static final Map<UUID, Pair> SEL = new HashMap<>();

    public static void setPos1(UUID p, BlockPos pos) {
        Pair pr = SEL.getOrDefault(p, new Pair(null, null));
        SEL.put(p, new Pair(pos.immutable(), pr.b()));
    }

    public static void setPos2(UUID p, BlockPos pos) {
        Pair pr = SEL.getOrDefault(p, new Pair(null, null));
        SEL.put(p, new Pair(pr.a(), pos.immutable()));
    }

    @Nullable public static BlockPos getPos1(UUID p) { Pair pr = SEL.get(p); return pr == null ? null : pr.a(); }
    @Nullable public static BlockPos getPos2(UUID p) { Pair pr = SEL.get(p); return pr == null ? null : pr.b(); }

    public static boolean hasBoth(UUID p) {
        Pair pr = SEL.get(p);
        return pr != null && pr.a() != null && pr.b() != null;
    }

    public static void clear(UUID p) { SEL.remove(p); }
}
