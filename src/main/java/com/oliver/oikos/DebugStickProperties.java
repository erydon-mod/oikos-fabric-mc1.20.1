package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.Collection;

/** Player controls only. Saved states and the state manager stay intact. */
public final class DebugStickProperties {
    private DebugStickProperties() {}

    public static Collection<Property<?>> visible(Collection<Property<?>> properties, BlockState state,
                                                   BlockView world, BlockPos pos) {
        var block = state.getBlock();
        if (block instanceof JoineryBlock) return java.util.List.of(JoineryBlock.FACING);
        if (block instanceof SwitchBlock) return java.util.List.of();
        if (block instanceof FourPosterBedBlock) return java.util.List.of(FourPosterBedBlock.BEDDING);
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
            return properties.stream().filter(p -> p != CeilingLightBlock.PART
                    && (p != PictureLightBlock.FACING || rotate)).toList();
        }
        if (block instanceof ChairBlock) {
            boolean canMove = state.get(ChairBlock.TUCKED) || ChairBlock.canTuck(world, pos, state);
            return properties.stream().filter(p -> p != ChairBlock.HALF && (p != ChairBlock.TUCKED || canMove)).toList();
        }
        if (block instanceof PanellingBlock) {
            boolean inlaid = PanellingBlock.hasVeneer(state);
            return properties.stream().filter(p -> p != PanellingBlock.PART && (p != PanellingBlock.INLAY || inlaid)).toList();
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
