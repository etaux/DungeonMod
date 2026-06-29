package com.example.dungeonmod.instance;

import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.Objective;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Runtime state of one live, copied dungeon in the instances dimension.
 *
 * <p>It owns translated coordinates (box / entrance / chests / spawners are the
 * template positions shifted by {@link #offset}) and a per-instance copy of the
 * objectives' progress. Per-player loot and spawner wave state live in the copied
 * block entities themselves (they were copied with NBT), so they are naturally
 * per-instance.
 */
public class ActiveInstance {

    public final UUID instanceId = UUID.randomUUID();
    public final UUID templateDungeonId;     // which template this is a copy of
    public final UUID reservedBy;            // party/solo id that owns this instance
    public final int slot;                   // grid slot index
    public final Vec3i offset;               // dstMin - srcMin

    public final BlockPos min, max;          // translated box (instances dimension)
    @Nullable public final BlockPos entrance;
    public final List<BlockPos> rewardChests = new ArrayList<>();
    public final List<BlockPos> spawners = new ArrayList<>();

    // Per-instance objective progress (independent of the template).
    public final List<Objective> objectives = new ArrayList<>();

    // Participants (UUIDs that may pause the cooldown by returning).
    public final Set<UUID> participants = new LinkedHashSet<>();

    // Lifecycle / timing.
    public boolean copying = true;           // true until the copy job completes
    public long runStartTick = -1;
    public long cooldownRemainingTicks = -1; // -1 = not pending
    public boolean cooldownPaused = false;

    public ActiveInstance(Dungeon template, UUID reservedBy, int slot, BlockPos dstMin) {
        this.templateDungeonId = template.id();
        this.reservedBy = reservedBy;
        this.slot = slot;
        BlockPos srcMin = template.min();
        this.offset = new Vec3i(dstMin.getX() - srcMin.getX(),
                                dstMin.getY() - srcMin.getY(),
                                dstMin.getZ() - srcMin.getZ());
        this.min = translate(template.min());
        this.max = translate(template.max());
        this.entrance = template.entrance() != null ? translate(template.entrance()) : null;
        for (BlockPos c : template.rewardChests()) rewardChests.add(translate(c));
        for (BlockPos s : template.spawners()) spawners.add(translate(s));
        // Copy objective definitions (fresh progress).
        for (Objective o : template.objectives()) {
            Objective copy = new Objective(o.id(), o.description());
            copy.setType(o.type());
            copy.setTarget(o.target());
            copy.setCount(o.count());
            objectives.add(copy);
        }
    }

    public BlockPos translate(BlockPos p) {
        return new BlockPos(p.getX() + offset.getX(), p.getY() + offset.getY(), p.getZ() + offset.getZ());
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    @Nullable
    public Objective objectiveById(String id) {
        if (id == null) return null;
        for (Objective o : objectives) if (o.id().equalsIgnoreCase(id)) return o;
        return null;
    }

    public boolean allObjectivesDone() {
        if (objectives.isEmpty()) return false;
        for (Objective o : objectives) if (!o.done()) return false;
        return true;
    }

    public boolean isParticipant(UUID id) { return id != null && participants.contains(id); }
    public void addParticipant(UUID id) { if (id != null) participants.add(id); }
}
