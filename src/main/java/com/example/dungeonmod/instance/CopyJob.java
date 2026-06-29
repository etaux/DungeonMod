package com.example.dungeonmod.instance;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A single in-progress region copy from a source level/box to a destination origin.
 *
 * <p>The copy walks the source box in (x, z, y) order, copying a budget of blocks
 * per server tick to avoid lag spikes on large dungeons. Block entities are copied
 * with their NBT. When {@link #done} is true, an optional callback can run.
 */
public class CopyJob {

    public final ServerLevel srcLevel;
    public final ServerLevel dstLevel;
    public final BlockPos srcMin;   // inclusive
    public final BlockPos srcMax;   // inclusive
    public final BlockPos dstMin;   // where srcMin maps to in the destination

    public final int sizeX, sizeY, sizeZ;

    // Iteration cursor (relative coordinates within the box).
    private int cx = 0, cy = 0, cz = 0;
    private boolean done = false;

    /** Optional callback fired once the copy finishes (on the server thread). */
    public Runnable onComplete = null;

    public CopyJob(ServerLevel srcLevel, BlockPos srcMin, BlockPos srcMax,
                   ServerLevel dstLevel, BlockPos dstMin) {
        this.srcLevel = srcLevel;
        this.dstLevel = dstLevel;
        this.srcMin = srcMin.immutable();
        this.srcMax = srcMax.immutable();
        this.dstMin = dstMin.immutable();
        this.sizeX = srcMax.getX() - srcMin.getX() + 1;
        this.sizeY = srcMax.getY() - srcMin.getY() + 1;
        this.sizeZ = srcMax.getZ() - srcMin.getZ() + 1;
    }

    public boolean isDone() { return done; }

    public long totalBlocks() { return (long) sizeX * sizeY * sizeZ; }

    public long copiedBlocks() {
        // blocks fully processed so far given the (x -> z -> y) iteration order
        return ((long) cx * sizeZ + cz) * sizeY + cy;
    }

    /** Advance the iteration cursor by one block. Returns false when finished. */
    boolean advance() {
        cy++;
        if (cy >= sizeY) { cy = 0; cz++; }
        if (cz >= sizeZ) { cz = 0; cx++; }
        if (cx >= sizeX) { done = true; return false; }
        return true;
    }

    int relX() { return cx; }
    int relY() { return cy; }
    int relZ() { return cz; }

    void markDone() { this.done = true; }
}
