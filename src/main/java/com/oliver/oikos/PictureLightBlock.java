package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;

/** Fixed fittings. Wall fixtures stay in the cell outside the wall as their mounts follow the panel. */
public class PictureLightBlock extends HorizontalFacingBlock {
    public static final BooleanProperty LIT = Properties.LIT;
    public enum Size implements StringIdentifiable {
        STANDARD, LARGE;
        @Override public String asString() { return this == LARGE ? "large" : "standard"; }
    }

    public static final EnumProperty<Size> SIZE = EnumProperty.of("size", Size.class);

    public enum Shade implements StringIdentifiable {
        SQUARE, ROUND;
        @Override public String asString() { return this == ROUND ? "round" : "square"; }
    }

    public static final EnumProperty<Shade> SHADE = EnumProperty.of("shade", Shade.class);

    public static boolean large(BlockState state) {
        return state.contains(SIZE) && state.get(SIZE) == Size.LARGE;
    }

    public static final IntProperty OFFSET = IntProperty.of("offset", 0, 7);
    public static final BooleanProperty EXTENDED = BooleanProperty.of("extended");

    /** The sculpture arm brings either aperture to 55/64 from the plate.
     * Only the arm extends, never the rose or shade. */
    public static double extension(BlockState state) {
        if (state == null || !state.contains(EXTENDED) || !state.get(EXTENDED)) return 0;
        return (55 - ((PictureLightBlock) state.getBlock()).fixture.sourceDepth) / 64;
    }

    static PictureLightBlock create(Settings settings, LightFixture fixture) {
        if (fixture.pendant()) return fixture.flames == null ? new CeilingLightBlock(settings, fixture)
                : new CeilingLightBlock.Wheel(settings);
        if (fixture.picture()) return new Picture(settings, fixture);
        if (fixture == LightFixture.MODERN_TABLE) return new ModernTableLamp(settings);
        if (fixture.mount == LightFixture.Mount.WALL) return fixture.flames == null
                ? new WallLight(settings, fixture) : new WallCandelabra(settings, fixture);
        return fixture.flames == null ? new PictureLightBlock(settings, fixture) : new Candelabra(settings, fixture);
    }

    private static final class ModernTableLamp extends PictureLightBlock {
        ModernTableLamp(Settings settings) { super(settings, LightFixture.MODERN_TABLE); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(SHADE);
        }
    }

    private static class WallLight extends PictureLightBlock {
        WallLight(Settings settings, LightFixture fixture) { super(settings, fixture); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(OFFSET);
        }
    }

    private static final class Picture extends WallLight {
        Picture(Settings settings, LightFixture fixture) { super(settings, fixture); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(EXTENDED);
        }
    }

    private static final class WallCandelabra extends WallLight {
        WallCandelabra(Settings settings, LightFixture fixture) { super(settings, fixture); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(SIZE);
        }
    }

    private static final class Candelabra extends PictureLightBlock {
        Candelabra(Settings settings, LightFixture fixture) { super(settings, fixture); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(SIZE);
        }
    }

    private final LightFixture fixture;
    private final VoxelShape[][] outlines;
    private final VoxelShape[][] alternateOutlines;

    public PictureLightBlock(Settings settings, LightFixture fixture) {
        super(settings.noCollision().nonOpaque().dynamicBounds().luminance(state -> 0)
                .pistonBehavior(PistonBehavior.DESTROY));
        this.fixture = fixture;
        outlines = shapes(false);
        alternateOutlines = getDefaultState().contains(SIZE) || fixture.picture() || fixture == LightFixture.MODERN_TABLE
                ? shapes(true) : outlines;
        var state = getDefaultState().with(FACING, Direction.NORTH).with(LIT, true);
        if (state.contains(OFFSET)) state = state.with(OFFSET, 0);
        if (state.contains(EXTENDED)) state = state.with(EXTENDED, false);
        if (state.contains(SHADE)) state = state.with(SHADE, Shade.SQUARE);
        setDefaultState(state.contains(SIZE) ? state.with(SIZE, Size.STANDARD) : state);
    }

    private static final int PARTS = CeilingLightBlock.Part.values().length;

    public static boolean recessed(BlockView world, BlockPos pos) {
        return world.getBlockState(pos.up()).getBlock() instanceof CofferedCeilingBlock;
    }

    // Eight usual layer drops, plus the dressing table's exact 54/64 surface.
    private static final int DRESSING_DROP = 64 - DressingTableBlock.HEIGHT;

    private VoxelShape[][] shapes(boolean alternate) {
        int variants = deskMounted() ? 9 : wallMounted() ? 8 : fixture.pendant() ? PARTS * 2 : 2;
        var shapes = new VoxelShape[4][variants];
        for (Direction front : Direction.Type.HORIZONTAL) {
            var row = shapes[front.getHorizontal()];
            if (fixture.pendant()) {
                for (var role : CeilingLightBlock.Part.values()) {
                    row[role.ordinal()] = new Outline(front, fixture, role, alternate, 0).shape;
                    row[PARTS + role.ordinal()] = switch (role) {
                        case SINGLE, TOP -> new Outline(front, fixture, role, alternate, 64 * CofferedCeilingBlock.RECESS).shape;
                        default -> row[role.ordinal()];
                    };
                }
                continue;
            }
            var shape = new Outline(front, fixture, CeilingLightBlock.Part.SINGLE, alternate, 0).shape;
            row[0] = shape;
            if (fixture.mount == LightFixture.Mount.CEILING) {
                row[1] = shape.offset(0, CofferedCeilingBlock.RECESS, 0);
                continue;
            }
            for (int i = 1; i < variants; i++) {
                row[i] = deskMounted() ? shape.offset(0, i == 8 ? -DRESSING_DROP / 64.0 : -i / 8.0, 0)
                        : shape.offset(-i * front.getOffsetX() / 8.0, 0, -i * front.getOffsetZ() / 8.0);
            }
        }
        return shapes;
    }

    public LightFixture fixture() {
        return fixture;
    }

    public boolean deskMounted() {
        return fixture.mount == LightFixture.Mount.DESK;
    }

    public boolean wallMounted() {
        return fixture.mount == LightFixture.Mount.WALL;
    }

    /** Picking geometry in the same local 64ths as the turned meshes. Keep the
     * empty space between suspension rods and through the iron hoop selectable. */
    private static final class Outline {
        private final Direction front;
        private final double base, depth, extra;
        private final ArrayDeque<VoxelShape> pieces = new ArrayDeque<>();
        private final VoxelShape shape;

        Outline(Direction front, LightFixture fixture, CeilingLightBlock.Part role, boolean alternate, double rise) {
            this.front = front;
            boolean large = alternate && fixture.flames != null;
            base = fixture.mountY;
            extra = alternate && fixture.picture() ? 55 - fixture.sourceDepth : 0;
            depth = fixture.mount == LightFixture.Mount.WALL ? 0 : 32;
            boolean canopy = role == CeilingLightBlock.Part.SINGLE || role == CeilingLightBlock.Part.TOP;
            boolean body = role == CeilingLightBlock.Part.SINGLE || role == CeilingLightBlock.Part.BOTTOM;
            switch (fixture) {
                case GEORGIAN_PICTURE -> {
                    part(6.25, -3.5, 3.5, 0, 2);
                    part(3.5, -6.25, 6.25, 0, 2);
                    part(5.25, -5.25, 5.25, 0, 2);
                    part(3, -3, 3, 2, 4);
                    part(2.375, -1.25, 1.25, 4, 7);
                    part(1, -.5, 3, 5.6, 10.5);
                    part(1, 1.5, 4, 10.5, 21.5);
                    part(1, -.5, 3, 21.5, 26);
                    part(1, -3.5, 1, 26, 30.5);
                    part(2.375, -5.5, -1.25, 28.5, 32.5);
                    part(18, -10, -5.5, 26.5, 34.5);
                }
                case MODERN_PICTURE -> {
                    part(6.75, -2.75, 2.75, 0, 1.5);
                    part(1.25, -1.25, 1.25, 1.5, 19);
                    part(1, -3.5, .5, 18, 22);
                    part(1, -5.5, -2, 20, 23.5);
                    part(20, -10.375, -5, 19.75, 25.25);
                }
                case GEORGIAN_TABLE -> {
                    disc(4.9, 0, 1.55);
                    disc(2.65, 1.55, 4.5);
                    box(4.5, 1.7, 1.5, 1.35, 2.25, .85);
                    disc(1, 4.5, 39.6);
                    disc(8.9, 39.6, 46);
                    disc(8.5, 46, 52.5);
                }
                case MODERN_TABLE -> {
                    part(8, 0, 16.4, -8, 8);
                    part(1.55, 16.4, 16.75, -1.55, 1.55);
                    part(.85, 16.75, 23.7, -.85, .85);
                    if (alternate) {
                        disc(15.36, 23.7, 33);
                        disc(14.25, 33, 42.5);
                    } else {
                        part(13.57, 23.7, 33, -13.57, 13.57);
                        part(12.6, 33, 42.5, -12.6, 12.6);
                    }
                }
                case GOTHIC_TABLE -> {
                    disc(7.5, 0, 4);
                    disc(4.5, 4, 22);
                    disc(14, 22, 29);
                    disc(12, 29, 34);
                    disc(10, 34, 39);
                    disc(2, 39, 43);
                }
                case MODERN_WALL -> {
                    part(2.75, -6.75, 6.75, 0, 1.5);
                    part(1.5, -3, 1, 1.5, 11.5);
                    part(3.75, -6, -3, 6.5, 14);
                    part(5.25, -18.75, -5.5, 4, 15.5);
                }
                case GEORGIAN_WALL -> {
                    part(2.5, -12, -7, 0, 2.5);
                    part(8.5, -8, 0, 0, 8.5);
                    part(13.75, -5, 5.5, 0, 13.75);
                    part(15.75, -1, 5.5, 0, 8);
                    part(8, -1, 5.5, 13.75, 16.25);
                }
                case GOTHIC_WALL -> {
                    part(1.75, -13, 13, 0, 2);
                    part(4.25, -8.75, 8.75, 0, 1.75);
                    part(3.5, -9, 0, 1, 6);
                    double span = large ? 18 : 11;
                    double reach = large ? 18 : 14.75;
                    for (int x : new int[]{-1, 1}) {
                        box(span*.54*x, reach*.6, span*.35, -10.75, -3.25, reach*.33);
                        box(span*x, reach, 4, -10, .75, 4);
                        box(span*x, reach, 1.75, 0, 17.5, 1.75);
                    }
                    if (large) {
                        part(1.5, -9.5, 1, 2, 24);
                        part(4, -.5, 4, 20, 28);
                        part(1.75, 4, 21.6, 22.25, 25.75);
                    }
                }
                case MODERN_DESK -> {
                    part(8.25, 0, 2.25, -13, 3.5);
                    part(1.5, 2, 28, -11, -7.5);
                    part(1.25, 27, 32, -9, -4);
                    part(1.25, 31, 34.25, -6, 7);
                    part(1.25, 27, 32, 5, 10);
                    part(1.5, 24, 28, 8, 11.5);
                    part(7.75, 20, 25.25, 2, 19);
                    part(11.25, 15.75, 22, .75, 22.75);
                }
                case GEORGIAN_DESK -> {
                    part(8.25, 0, 4, -9.75, 7);
                    part(2.25, 4, 20, -3.75, 1);
                    part(12, 16, 20, -3.5, 3.5);
                    for (int x : new int[]{-1, 1}) box(13.5*x, 2, 2.5, 18, 30, 4.75);
                    part(17.5, 27, 32, -1, 6.5);
                    part(12.5, 26, 35, -2, 9.5);
                    box(9.6, 6.4, 1, 16, 29, 1);
                }
                case GOTHIC_DESK -> {
                    part(7, 0, 6, -8, 5.25);
                    part(2, 5, 20, -2, 2);
                    disc(5.5, 18, 21);
                    part(1.75, 21, large ? 47 : 40.75, -1.75, 1.75);
                    if (large) for (int sign : new int[]{-1, 1}) {
                        box(sign*7, 0, 7, 9, 15, 1.5);
                        box(sign*14, 0, 3.8, 12, 21, 3.8);
                        box(sign*14, 0, 1.75, 21, 38, 1.75);
                    }
                }
                case MODERN_FLUSH -> {
                    disc(12.5, -2, 0);
                    disc(17.5, -6.5, -1.5);
                    disc(13.5, -8, -6);
                }
                case GEORGIAN_FLUSH -> {
                    disc(16.75, -6, 0);
                    disc(15, -9, -6);
                    disc(12, -12, -9);
                    disc(5, -13.5, -12);
                    disc(2.5, -16.75, -13.5);
                }
                case MODERN_PENDANT -> {
                    if (canopy) part(rise == 0 ? 35.75 : 18.75, rise - 2.75, rise, -2.75, 2.75);
                    if (rise == 0) {
                        for (int x : new int[]{-32, 32}) box(x, 0, 1, body ? -44 : -64, canopy ? -2.75 : 0, 1);
                    } else {
                        stays(2, 0, 15, 32, rise - 2.75, body ? -41.5 : -64);
                        if (body) for (int x : new int[]{-32, 32}) box(x, 0, 1, -44, -41.5, 1);
                    }
                    if (body) part(56, -51, -43, -4, 4);
                }
                case GEORGIAN_PENDANT -> {
                    if (canopy) {
                        disc(7.75, rise - 3, rise);
                        disc(2.5, rise - 8, rise - 3);
                    } else if (body) {
                        disc(5.5, -3, 0);
                        disc(1.5, -6.5, -3);
                    }
                    if (!body) {
                        part(1.75, -64, canopy ? rise - 8 : 0, -1.75, 1.75);
                        break;
                    }
                    stays(3, .34, 4.5, 28, rise - 1, -39);
                    disc(28.75, -45, -38);
                    disc(25.5, -49, -45);
                    disc(21, -52, -49);
                    disc(15, -55, -52);
                    disc(7.5, -57, -55);
                    disc(3.25, -60.5, -57);
                }
                case GOTHIC_PENDANT -> {
                    if (canopy) disc(6.25, rise - 4, rise);
                    if (body || canopy) disc(2.5, rise - 10.25, canopy ? rise - 4 : 0);
                    if (!body) {
                        part(1.75, -64, canopy ? rise - 10.25 : 0, -1.75, 1.75);
                        break;
                    }
                    double radius = large ? 41 : 31.92;
                    int count = large ? 12 : 8;
                    stays(3, Math.PI / 2 - .151, 2, radius, rise - 7, -53);
                    for (int i = 0; i < 3; i++) {
                        double angle = i * 2 * Math.PI / 3 + .151;
                        box(radius * Math.sin(angle), radius * Math.cos(angle), 1.25, -61.6, -52, 1.25);
                    }
                    for (int i = 0; i < count; i++) {
                        double angle = (i + .5) * 2 * Math.PI / count + .151;
                        double x = radius * Math.sin(angle), z = radius * Math.cos(angle);
                        box(x, z, 3, -54, -49, 3);
                        box(x, z, 1.5, -49, -32, 1.5);
                    }
                    // Sixteen short sections approximate the open wheel.
                    for (int i = 0; i < 16; i++) {
                        double angle = i * Math.PI / 8;
                        double x = Math.cos(angle), z = Math.sin(angle);
                        double arc = radius * .203;
                        box(radius*x, radius*z, 1.5 + arc*Math.abs(z), -57.5, -52.75, 1.5 + arc*Math.abs(x));
                    }
                }
            }
            // Pairwise unions avoid rebuilding the entire stepped suspension for each small link.
            while (pieces.size() > 1) {
                pieces.add(VoxelShapes.combine(pieces.remove(), pieces.remove(), BooleanBiFunction.OR));
            }
            shape = pieces.remove();
        }

        private void stays(int count, double phase, double topRadius, double radius, double top, double bottom) {
            for (int i = 0; i < count; i++) {
                double a = phase + i * 2 * Math.PI / count;
                double x = Math.cos(a), z = Math.sin(a);
                for (int j = 0; j < 6; j++) {
                    double r = topRadius + (radius - topRadius) * (j + .5) / 6;
                    double padding = (radius - topRadius) / 12;
                    box(r*x, r*z, 1.5 + padding*Math.abs(x),
                            top + (bottom-top)*(j+1)/6, top + (bottom-top)*j/6, 1.5 + padding*Math.abs(z));
                }
            }
        }

        private void disc(double r, double low, double high) {
            part(r, low, high, -.5*r, .5*r);
            part(.5*r, low, high, -r, r);
            part(.82*r, low, high, -.82*r, .82*r);
        }

        private void part(double halfWidth, double low, double high, double near, double far) {
            if (near > 12) near += extra;
            if (far > 12) far += extra;
            box(0, (near + far) / 2, halfWidth, low, high, (far - near) / 2);
        }

        private void box(double x, double z, double halfWidth, double low, double high, double halfDepth) {
            double dx = front.getOffsetX(), dz = front.getOffsetZ();
            double cx = 32 + (depth + z - 32)*dx + x*dz;
            double cz = 32 + (depth + z - 32)*dz - x*dx;
            double hx = dx == 0 ? halfWidth : halfDepth, hz = dz == 0 ? halfWidth : halfDepth;
            var part = VoxelShapes.cuboid((cx-hx)/64, (base+low)/64, (cz-hz)/64,
                    (cx+hx)/64, (base+high)/64, (cz+hz)/64);
            pieces.add(part);
        }
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(FACING)));
    }

    @Override
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext context) {
        var side = context.getSide();
        var front = wallMounted() && side.getAxis().isHorizontal() ? side : context.getHorizontalPlayerFacing().getOpposite();
        return wallMounted() || side == supportFace(front)
                ? getDefaultState().with(FACING, front) : null;
    }

    private Direction supportFace(Direction front) {
        return switch (fixture.mount) {
            case WALL -> front;
            case DESK -> Direction.UP;
            case CEILING -> Direction.DOWN;
        };
    }

    static boolean supports(BlockState support, BlockView world, BlockPos pos, Direction face) {
        if (face == Direction.UP && (support.getBlock() instanceof TableBlock
                || recess64(support, world, pos) > 0)) return true;
        if (face.getAxis().isHorizontal() && support.getBlock() instanceof PanellingBlock) {
            return support.get(FACING).getAxis() == face.getAxis();
        }
        return support.isSideSolidFullSquare(world, pos, face);
    }

    @Override
    public boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        if (wallMounted()) return true;
        var face = supportFace(state.get(FACING));
        var support = pos.offset(face.getOpposite());
        return supports(world.getBlockState(support), world, support, face);
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbour,
                                                WorldAccess world, BlockPos pos, BlockPos neighbourPos) {
        if (wallMounted()) return state;
        var front = supportFace(state.get(FACING));
        return side == front.getOpposite() && !supports(neighbour, world, neighbourPos, front)
                ? Blocks.AIR.getDefaultState() : state;
    }

    // A desk light owns the cell above its board. For other mods accept flat,
    // full-width layers or slabs without depending on a particular "top" flag.
    private static int recess64(BlockState support, BlockView world, BlockPos pos) {
        if (support == null) return 0;
        if (TableBlock.isLow(support)) return 32;
        if (support.getBlock() instanceof BedsideBlock) return 64 - BedsideBlock.HEIGHT;
        if (support.getBlock() instanceof DressingTableBlock) return DRESSING_DROP;
        if (!support.contains(Properties.LAYERS) && !support.contains(Properties.SLAB_TYPE)) return 0;
        var shape = support.getOutlineShape(world, pos);
        if (shape.isEmpty()) return 0;
        double height = shape.getMax(Direction.Axis.Y);
        if (height <= 0 || height >= 1 || height * 8 != Math.rint(height * 8)) return 0;
        var board = VoxelShapes.cuboid(0, 0, 0, 1, height, 1);
        return VoxelShapes.matchesAnywhere(board, shape, BooleanBiFunction.NOT_SAME) ? 0 : 64 - (int) (height * 64);
    }

    public static int deskDrop64(BlockView world, BlockPos pos) {
        var below = pos.down();
        return recess64(world.getBlockState(below), world, below);
    }

    public static double inset(BlockView world, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof SwitchBlock plate) return plate.inset(world, pos, state.get(FACING));
        return state.getBlock() instanceof PictureLightBlock light && light.wallMounted()
                ? Math.min(7, PanellingBlock.insetEighths(world, pos, state.get(FACING)) + state.get(OFFSET)) / 8.0 : 0;
    }

    public static double sourceDepth(BlockState state) {
        var fixture = ((PictureLightBlock) state.getBlock()).fixture();
        return (large(state) && fixture == LightFixture.GOTHIC_WALL ? 20 : fixture.sourceDepth) / 64 + extension(state);
    }

    /** Absolute centre of the light aperture or candle flame. */
    public static Vec3d source(BlockView world, BlockPos pos, BlockState state) {
        var fixture = ((PictureLightBlock) state.getBlock()).fixture();
        double drop = fixture.mount == LightFixture.Mount.DESK ? deskDrop64(world, pos) / 64.0 : 0;
        double height = fixture.sourceY;
        if (fixture.mount == LightFixture.Mount.CEILING && !fixture.pendant() && recessed(world, pos)) {
            height += 64 * CofferedCeilingBlock.RECESS;
        }
        if (large(state)) {
            if (fixture == LightFixture.GOTHIC_WALL) height = 58;
            if (fixture == LightFixture.GOTHIC_DESK) height = 38.5;
        }
        return Vec3d.ofBottomCenter(pos).add(0, height / 64 - drop, 0)
                .offset(state.get(FACING), sourceDepth(state) - .5 - inset(world, pos, state));
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        var front = state.get(FACING);
        int index = wallMounted() ? (int) (8 * inset(world, pos, state))
                : fixture.pendant() ? state.get(CeilingLightBlock.PART).ordinal() : 0;
        if (deskMounted()) {
            int drop = deskDrop64(world, pos);
            index = drop == DRESSING_DROP ? 8 : drop / 8;
        }
        if (fixture.mount == LightFixture.Mount.CEILING && recessed(world, pos)) {
            index += fixture.pendant() ? PARTS : 1;
        }
        boolean alternate = large(state) || extension(state) > 0 || state.contains(SHADE) && state.get(SHADE) == Shade.ROUND;
        return (alternate ? alternateOutlines : outlines)[front.getHorizontal()][index];
    }

    /** Owner minus ray cell for horizontal projections. */
    public boolean projects(BlockState state, int dx, int dz) {
        var front = state.get(FACING);
        if (wallMounted()) return dx == front.getOffsetX() && dz == front.getOffsetZ();
        if (!fixture.pendant() || Math.abs(dx) + Math.abs(dz) != 1) return false;
        var shape = (large(state) ? alternateOutlines : outlines)[front.getHorizontal()][state.get(CeilingLightBlock.PART).ordinal()];
        var axis = dx == 0 ? Direction.Axis.Z : Direction.Axis.X;
        return dx + dz > 0 ? shape.getMin(axis) < 0 : shape.getMax(axis) > 1;
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              Hand hand, BlockHitResult hit) {
        // Leave debug editing and building gestures to the held item.
        if (player.getMainHandStack().isOf(Items.DEBUG_STICK) || player.getOffHandStack().isOf(Items.DEBUG_STICK)
                || player.isSneaking() && !player.getStackInHand(hand).isEmpty()
                || fixture.pendant() && hit.getSide() == Direction.DOWN && player.getStackInHand(hand).isOf(asItem())) {
            return ActionResult.PASS;
        }
        if (world.isClient) return ActionResult.SUCCESS;
        if (player.isSpectator() || !player.canModifyBlocks() || !world.canPlayerModifyAt(player, pos)) {
            return ActionResult.FAIL;
        }
        return world.setBlockState(pos, state.cycle(LIT), Block.NOTIFY_ALL)
                ? ActionResult.CONSUME : ActionResult.FAIL;
    }
}
