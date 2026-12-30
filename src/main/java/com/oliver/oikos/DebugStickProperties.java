package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.Collection;

/** Player controls only. Saved states and the state manager stay intact. */
public final class DebugStickProperties {
    private DebugStickProperties() {}

    public static BlockState turnDeskLamp(BlockState state, boolean reverse) {
        int heading = state.get(PictureLightBlock.FACING).getHorizontal() * 2 + (PictureLightBlock.diagonal(state) ? 1 : 0);
        return PictureLightBlock.deskFacing(state, heading + (reverse ? -1 : 1));
    }

    public static String deskHeading(BlockState state) {
        var front = state.get(PictureLightBlock.FACING);
        if (!PictureLightBlock.diagonal(state)) return front.asString();
        var next = front.rotateYClockwise();
        return front.getOffsetX() == 0 ? front.asString() + "_" + next.asString() : next.asString() + "_" + front.asString();
    }

    /** Return null when vanilla should handle the edit itself. */
    public static Boolean editCluster(ServerPlayerEntity player, World world, BlockPos pos, BlockState next) {
        var old = world.getBlockState(pos);
        if (!next.isOf(old.getBlock())) return null;
        if (old.getBlock() instanceof WindowBlock) {
            return WindowBlock.edit(new BookshelfDoorBlock.ServerPanel(world, player, true), pos, next);
        }
        if (old.getBlock() instanceof JoineryBlock joinery) {
            return joinery.editFacing(new BookshelfDoorBlock.ServerPanel(world, player, true),
                    pos, next.get(JoineryBlock.FACING));
        }
        if (old.getBlock() instanceof RailingBlock) {
            return RailingBlock.editSpacing(new BookshelfDoorBlock.ServerPanel(world, player, true),
                    pos, next.get(RailingBlock.SPACING));
        }
        if (old.getBlock() instanceof WineRackBlock rack) {
            return rack.edit(new BookshelfDoorBlock.ServerPanel(world, player, true), pos, next);
        }
        if (old.getBlock() instanceof FourPosterBedBlock) {
            return FourPosterBedBlock.dress(world, pos, next, at ->
                    world.isChunkLoaded(at) && world.canPlayerModifyAt(player, at));
        }
        if (old.getBlock() instanceof BlindBlock && old.get(BlindBlock.POSITION) != next.get(BlindBlock.POSITION)) {
            return SwitchLights.adjustBlind(player, pos, next.get(BlindBlock.POSITION));
        }
        if (old.getBlock() instanceof BlindBlock) {
            return SwitchLights.rotateBlind(player, pos, next.get(BlindBlock.FACING));
        }
        if (old.getBlock() instanceof TableBlock || old.getBlock() instanceof BedroomFurniture) {
            return FurnitureCluster.edit(new BookshelfDoorBlock.ServerPanel(world, player, true), pos, next);
        }
        if (BookshelfDoorBlock.isDoor(old)) {
            return BookshelfDoorBlock.editPanel(new BookshelfDoorBlock.ServerPanel(world, player, true), pos, next);
        }
        return null;
    }

    public static Collection<Property<?>> visible(Collection<Property<?>> properties, BlockState state,
                                                   BlockView world, BlockPos pos) {
        var block = state.getBlock();
        if (block instanceof RailingBlock) return java.util.List.of(RailingBlock.SPACING);
        if (block instanceof JoineryBlock) return java.util.List.of(JoineryBlock.FACING);
        if (block instanceof SwitchBlock) return java.util.List.of();
        if (block instanceof FourPosterBedBlock) return java.util.List.of(FourPosterBedBlock.BEDDING);
        if (block instanceof SpiralStairBlock) return java.util.List.of(SpiralStairBlock.FACING, SpiralStairBlock.CAP);
        if (block instanceof WindowBlock) return java.util.List.of(WindowBlock.GLASS, WindowBlock.SILL_SIDE,
                WindowBlock.FACING, WindowBlock.OPEN);
        if (block instanceof WoodLayerBlock) {
            return properties.stream().filter(p -> p != WoodLayerBlock.WATERLOGGED).toList();
        }
        if (block instanceof WoodStairsBlock) {
            return properties.stream().filter(p -> p == WoodStairsBlock.FACING
                    || p == WoodStairsBlock.HALF && !(block instanceof ShallowStairsBlock)).toList();
        }
        if (block instanceof PictureLightBlock light) {
            // Freestanding wall lights can be rotated inside niches.
            boolean rotate = light.wallMounted() || light.fixture().pendant()
                    || light.deskMounted() && light.fixture() != LightFixture.GOTHIC_TABLE
                    && light.fixture() != LightFixture.MODERN_TABLE;
            return properties.stream().filter(p -> p != CeilingLightBlock.PART && p != PictureLightBlock.DIAGONAL
                    && (p != PictureLightBlock.FACING || rotate)).toList();
        }
        if (block instanceof ChairBlock) {
            boolean canMove = state.get(ChairBlock.TUCKED) || ChairBlock.canTuck(world, pos, state);
            return properties.stream().filter(p -> p != ChairBlock.HALF && (p != ChairBlock.TUCKED || canMove)).toList();
        }
        if (block instanceof PanelDoorBlock) return java.util.List.of(PanelDoorBlock.FACING,
                BookshelfDoorBlock.OPEN, PanelDoorBlock.OFFSET);
        if (block instanceof PanellingBlock) {
            boolean inlaid = PanellingBlock.hasVeneer(state);
            return properties.stream().filter(p -> p != PanellingBlock.LAYOUT && p != PanellingBlock.WATERLOGGED
                    && (p != PanellingBlock.INLAY || inlaid)).toList();
        }
        if (block instanceof CabinetBlock) {
            return properties.stream().filter(p -> p != CabinetBlock.PART).toList();
        }
        if (block instanceof BookshelfDoorBlock) {
            return properties.stream().filter(p -> p != BookshelfDoorBlock.SWING_BACK).toList();
        }
        return properties;
    }
}
