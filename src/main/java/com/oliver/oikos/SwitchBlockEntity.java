package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/** Only the wall plate owns its circuit. No ticking or per-lamp list of switches. */
public final class SwitchBlockEntity extends BlockEntity {
    private SwitchData data;

    public SwitchBlockEntity(BlockPos pos, BlockState state) {
        super(Oikos.SWITCH_ENTITY, pos, state);
    }

    @Nullable
    public SwitchData data() {
        return data;
    }

    public void setData(@Nullable SwitchData data) {
        this.data = data;
        markDirty();
    }

    @Override
    protected void writeNbt(NbtCompound tag) {
        super.writeNbt(tag);
        if (data != null) tag.put("Circuit", data.toNbt());
    }

    @Override
    public void readNbt(NbtCompound tag) {
        super.readNbt(tag);
        data = SwitchData.fromNbt(tag.getCompound("Circuit"));
    }
}
