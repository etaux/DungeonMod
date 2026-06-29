package com.example.dungeonmod.instance;

import net.minecraft.core.BlockPos;

/**
 * Maps instance slot indices to coordinates in the instances dimension.
 *
 * <p>Slots are laid out on a 2D grid (X/Z) with a large spacing so dungeons never
 * overlap. Each slot's origin is where a template's {@code min()} corner is copied.
 * The grid is effectively unbounded; we just need a unique, stable origin per slot.
 */
public final class InstanceGrid {
    private InstanceGrid() {}

    /** Horizontal spacing between slots (blocks). Must exceed the largest dungeon footprint. */
    public static final int SPACING = 1024;

    /** Number of slots per grid row before wrapping to the next Z line. */
    public static final int ROW_LENGTH = 64;

    /** Base Y where each slot's min-corner is placed (template Y is preserved relative to this). */
    public static final int BASE_Y = 64;

    /** The min-corner origin (in the instances dimension) for the given slot index. */
    public static BlockPos originForSlot(int slot) {
        int gx = slot % ROW_LENGTH;
        int gz = slot / ROW_LENGTH;
        return new BlockPos(gx * SPACING, BASE_Y, gz * SPACING);
    }
}
