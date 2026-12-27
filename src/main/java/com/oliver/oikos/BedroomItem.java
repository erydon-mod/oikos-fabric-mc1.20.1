package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;

import java.util.LinkedHashMap;
import java.util.function.BiPredicate;

/** Like a vanilla BedItem, suppress neighbour updates until the whole structure exists. */
public final class BedroomItem extends BlockItem {
    private static final int STAGE = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.REDRAW_ON_MAIN_THREAD;

    public BedroomItem(Block block, Item.Settings settings) {
        super(block, settings);
    }

    static boolean canExtend(ItemPlacementContext context, BlockPos pos, BlockState state) {
        var world = context.getWorld();
        var player = context.getPlayer();
        return world.isInBuildLimit(pos) && world.getWorldBorder().contains(pos)
                && (player == null || world.canPlayerModifyAt(player, pos))
                && ItemPlacementContext.offset(context, pos, context.getSide()).canReplaceExisting()
                && world.canPlace(state, pos, player == null ? ShapeContext.absent() : ShapeContext.of(player));
    }

    @Override
    protected boolean place(ItemPlacementContext context, BlockState state) {
        return assemble(context.getWorld(), context.getBlockPos(), state);
    }

    static boolean assemble(WorldAccess world, BlockPos pos, BlockState state) {
        var before = new LinkedHashMap<BlockPos, BlockState>();
        BiPredicate<BlockPos, BlockState> write = (at, piece) -> {
            var old = world.getBlockState(at);
            if (!world.setBlockState(at, piece, STAGE)) return false;
            before.put(at, old);
            return true;
        };
        if (!write.test(pos, state)) return false;
        boolean complete = state.getBlock() instanceof FourPosterBedBlock
                ? FourPosterBedBlock.extensions(pos, state, write)
                : write.test(pos.offset(DressingTableBlock.towardsCentre(state)), state.cycle(DressingTableBlock.HALF));
        if (!complete) {
            before.forEach((at, old) -> world.setBlockState(at, old, STAGE));
            return false;
        }
        // A replaced plant can notify the cell above it. By this point every
        // post and rail has a valid partner, and each matching bed can join.
        before.forEach((at, old) -> {
            world.updateNeighbors(at, old.getBlock());
            old.prepare(world, at, Block.NOTIFY_LISTENERS);
            world.getBlockState(at).updateNeighbors(world, at, Block.NOTIFY_LISTENERS);
        });
        return true;
    }
}
