package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import com.oliver.oikos.RailingBlock;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class RailingSectionsTest {
    private static final BlockPos P = new BlockPos(15,64,-16);

    @BeforeAll static void init() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        if (Oikos.RAILINGS.isEmpty()) new Oikos().onInitialize();
    }

    @AfterEach void reset() { RailingSections.use(null); }

    static final class Scene implements BlockView {
        final HashMap<BlockPos,BlockState> cells = new HashMap<>();
        public int getHeight() { return 384; }
        public int getBottomY() { return -64; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public BlockState getBlockState(BlockPos pos) { return cells.getOrDefault(pos,Blocks.AIR.getDefaultState()); }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        void rail(BlockPos pos, BlockState state) {
            cells.put(pos,state);
            RailingSections.mark(this,pos);
        }
        BlockHitResult pick(double x, double y) {
            Vec3d from = Vec3d.of(P).add(x,y,-2);
            Vec3d to = from.add(0,0,5);
            return DoorTargeting.pick(this, from, BlockHitResult.createMissed(to,Direction.SOUTH,BlockPos.ofFloored(to)), null);
        }
    }

    @Test void aLoweredTwoByOneSpanCanBePickedOutsideBothOwnerCells() {
        var world = new Scene();
        var slab = Oikos.RAILINGS.get(0).getDefaultState().with(RailingBlock.PROFILE,RailingBlock.Profile.HALF);
        world.rail(P,slab);
        world.rail(P.add(2,0,1),slab);
        var hit = world.pick(1.51,-.35);
        assertEquals(HitResult.Type.BLOCK,hit.getType());
        assertEquals(P,hit.getBlockPos());
        var interaction = DoorTargeting.interactionHit(world,hit);
        assertEquals(P.getX()+1,interaction.getPos().x);
        assertEquals(P.getY(),interaction.getPos().y);
        assertEquals(hit.getSide(),interaction.getSide());
    }

    @Test void risingLandingCanBePickedInTheCellAboveIt() {
        var world = new Scene();
        var rail = Oikos.RAILINGS.get(3).getDefaultState();
        world.rail(P, rail);
        world.rail(P.east().up(), rail.with(RailingBlock.PROFILE,RailingBlock.Profile.STEEP_EAST));
        var hit = world.pick(.9,1.15);
        assertEquals(HitResult.Type.BLOCK,hit.getType());
        assertEquals(P,hit.getBlockPos());
    }

    @Test void everyLayerCanBePickedBelowItsOwnerAndReturnsTheCorrectUsePosition() {
        for (int layers=1;layers<8;layers++) {
            var world = new Scene();
            var surface = Oikos.POLISHED.get("oak_polished_layer").getDefaultState()
                    .with(net.minecraft.state.property.Properties.LAYERS,layers);
            world.cells.put(P.down(),surface);
            world.rail(P,RailingBlock.supported(Oikos.RAILINGS.get(0).getDefaultState(),surface));
            var hit = world.pick(.5, layers/8.-1 + .05);
            assertEquals(HitResult.Type.BLOCK,hit.getType());
            assertEquals(P,hit.getBlockPos());
            assertEquals(P.getY(), DoorTargeting.interactionHit(world,hit).getPos().y);
        }
    }

    @Test void obliqueChangesRefreshOnlyAdditionalSectionsWithRails() {
        var world = new Scene();
        var sections = new HashSet<BlockPos>();
        RailingSections.Redraw redraw = (x,y,z) -> sections.add(new BlockPos(x,y,z));
        RailingSections.mark(world, P);
        assertTrue(RailingSections.near(world,P.east().down()));
        assertFalse(RailingSections.near(world,P.east(2)));
        RailingSections.redraw(world, P.east(), redraw);
        assertTrue(sections.isEmpty());
        RailingSections.redraw(world, P.east(2).south(), redraw);
        assertEquals(java.util.Set.of(new BlockPos(0,4,-1)),sections);
        RailingSections.use(new Scene());
        assertFalse(RailingSections.near(world,P));
    }
}
