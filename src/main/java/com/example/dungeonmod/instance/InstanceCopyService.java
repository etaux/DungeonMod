package com.example.dungeonmod.instance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Copies dungeon template regions into the instances dimension, a budget of blocks
 * per server tick to avoid lag spikes on large dungeons.
 *
 * <p>Usage: {@link #enqueue(CopyJob)} a job, then call {@link #tick(MinecraftServer)}
 * every server tick (wired from the mod's tick handler). Each job copies block states
 * and block-entity NBT, mapping source coordinates to the destination origin.
 */
public final class InstanceCopyService {
    private InstanceCopyService() {}

    /** How many blocks to copy per server tick (across all active jobs). */
    private static volatile int blocksPerTick = 4096;

    private static final Deque<CopyJob> JOBS = new ArrayDeque<>();

    public static void setBlocksPerTick(int n) { blocksPerTick = Math.max(256, n); }
    public static int queueSize() { return JOBS.size(); }

    public static void enqueue(CopyJob job) {
        JOBS.addLast(job);
    }

    /** Process the active job(s), up to the per-tick block budget. */
    public static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) return;
        int budget = blocksPerTick;

        while (budget > 0 && !JOBS.isEmpty()) {
            CopyJob job = JOBS.peekFirst();
            int spent = step(job, budget);
            budget -= spent;
            if (job.isDone()) {
                JOBS.pollFirst();
                if (job.onComplete != null) {
                    try { job.onComplete.run(); } catch (Exception ignored) {}
                }
            }
        }
    }

    /** Copy up to {@code budget} blocks of this job. Returns the number copied. */
    private static int step(CopyJob job, int budget) {
        ServerLevel src = job.srcLevel;
        ServerLevel dst = job.dstLevel;
        HolderLookup.Provider srcReg = src.registryAccess();
        HolderLookup.Provider dstReg = dst.registryAccess();

        BlockPos.MutableBlockPos srcPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos dstPos = new BlockPos.MutableBlockPos();

        int copied = 0;
        while (copied < budget && !job.isDone()) {
            int rx = job.relX(), ry = job.relY(), rz = job.relZ();
            srcPos.set(job.srcMin.getX() + rx, job.srcMin.getY() + ry, job.srcMin.getZ() + rz);
            dstPos.set(job.dstMin.getX() + rx, job.dstMin.getY() + ry, job.dstMin.getZ() + rz);

            BlockState state = src.getBlockState(srcPos);
            // Place block (flag 2 = send to clients, no neighbor updates → faster & avoids cascades).
            dst.setBlock(dstPos, state, 2);

            // Copy block-entity data if any.
            BlockEntity srcBe = src.getBlockEntity(srcPos);
            if (srcBe != null) {
                CompoundTag tag = srcBe.saveWithFullMetadata(srcReg);
                BlockEntity dstBe = dst.getBlockEntity(dstPos);
                if (dstBe != null) {
                    dstBe.loadWithComponents(tag, dstReg);
                    dstBe.setChanged();
                }
            }

            copied++;
            // Advance to the next cell; when it returns false the job is finished.
            job.advance();
        }
        return copied;
    }

    /** Fill a destination box with air (used to clear an instance slot on reset). */
    public static void clearBox(ServerLevel dst, BlockPos min, BlockPos max) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    p.set(x, y, z);
                    dst.setBlock(p, air, 2);
                }
            }
        }
    }

    public static void cancelAll() { JOBS.clear(); }
}
