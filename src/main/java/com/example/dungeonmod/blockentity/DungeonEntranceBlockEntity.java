package com.example.dungeonmod.blockentity;

import com.example.dungeonmod.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

/** A glowing entrance block; once paired with a Dungeon Core it acts as the run entrance. */
public class DungeonEntranceBlockEntity extends BlockEntity {

    @Nullable private UUID dungeonId;

    public DungeonEntranceBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.DUNGEON_ENTRANCE_BE.get(), pos, state);
    }

    @Nullable public UUID getDungeonId() { return dungeonId; }

    public void setDungeonId(@Nullable UUID id) {
        this.dungeonId = id;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dungeonId = tag.hasUUID("dungeon") ? tag.getUUID("dungeon") : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (dungeonId != null) tag.putUUID("dungeon", dungeonId);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
