package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;

import static net.minecraft.state.property.Properties.HORIZONTAL_FACING;
import static net.minecraft.state.property.Properties.LIT;

/** Resolve a physical fitting on demand. No switch owns a lamp or caches its power state. */
public final class SwitchLights {
    private static final Identifier CHAIN = new Identifier("daedalon", "lantern_chain");
    private static final Identifier PART = new Identifier("daedalon", "lantern_part");
    private static final int MAX_CHAIN = 64; // Daedalon LanternPlacement.MAX_CHAIN

    private SwitchLights() {}

    private enum Kind { BLIND, SINGLE, PENDANT, ERYDON_PENDANT, WALL, MODERN, LANTERN }

    // Match the families' registry conventions, never arbitrary blocks with a lit property
    // (furnaces, campfires, invisible light_pendant_halo helper cells, etc.).
    private static @Nullable Kind kind(BlockState state) {
        if (state.getBlock() instanceof BlindBlock) return Kind.BLIND;
        if (!state.contains(LIT)) return null;
        if (state.getBlock() instanceof CeilingLightBlock) return Kind.PENDANT;
        if (state.getBlock() instanceof PictureLightBlock) return Kind.SINGLE;
        var id = id(state);
        if (id.getNamespace().equals("erydon")) {
            if (id.getPath().endsWith("_light_pendant")) return Kind.ERYDON_PENDANT;
            if (state.contains(HORIZONTAL_FACING) && id.getPath().endsWith("_light_wall")) return Kind.WALL;
            if (state.contains(HORIZONTAL_FACING) && id.getPath().endsWith("_light_modern")) return Kind.MODERN;
        }
        if (id.getNamespace().equals("daedalon") && id.getPath().endsWith("_lantern")) return Kind.LANTERN;
        return null;
    }

    private static Identifier id(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock());
    }

    public static boolean candidate(BlockState state) {
        if (state.isAir()) return false;
        if (kind(state) != null) return true;
        var id = id(state);
        return CHAIN.equals(id) || PART.equals(id);
    }

    /** A link remains stable as a pendant grows downwards. Lanterns can move into the next cell. */
    public static @Nullable BlockPos anchor(World world, BlockPos pos) {
        var fixture = resolve(new Live(world, null), pos);
        return fixture == null ? null : fixture.anchor();
    }

    public static @Nullable BlockPos body(World world, BlockPos pos) {
        var fixture = resolve(new Live(world, null), pos);
        return fixture == null ? null : fixture.bottom;
    }

    public enum Power { MISSING, OFF, ON }

    public static boolean lit(World world, BlockPos pos) {
        return power(world, pos) == Power.ON;
    }

    /** Distinguish a missing link from a dark lamp, just as the server does on a press. */
    public static Power power(World world, BlockPos pos) {
        var view = new Live(world, null);
        var fixture = resolve(view, pos);
        if (fixture == null) return Power.MISSING;
        for (int y = fixture.bottom.getY(); y <= fixture.top.getY(); y++) {
            if (!active(view.state(fixture.bottom.withY(y)))) return Power.OFF;
        }
        return Power.ON;
    }

    public static boolean toggle(ServerPlayerEntity player, List<BlockPos> anchors) {
        return apply(player, anchors, null);
    }

    public static boolean setLit(ServerPlayerEntity player, List<BlockPos> anchors, boolean on) {
        return apply(player, anchors, on);
    }

    private static boolean apply(ServerPlayerEntity player, List<BlockPos> anchors, @Nullable Boolean on) {
        return !player.isSpectator() && player.canModifyBlocks()
                && apply(new Live(player.getServerWorld(), player), anchors, on);
    }

    interface Access {
        boolean loaded(BlockPos pos);
        BlockState state(BlockPos pos);
        boolean permitted(BlockPos pos);
        boolean set(BlockPos pos, BlockState state);
    }

    private record Live(World world, @Nullable ServerPlayerEntity player) implements Access {
        public boolean loaded(BlockPos pos) { return world.isInBuildLimit(pos) && world.isChunkLoaded(pos); }
        public BlockState state(BlockPos pos) {
            return loaded(pos) ? world.getBlockState(pos) : Blocks.VOID_AIR.getDefaultState();
        }
        public boolean permitted(BlockPos pos) {
            return player != null && loaded(pos) && world.canPlayerModifyAt(player, pos);
        }
        public boolean set(BlockPos pos, BlockState state) {
            return world.setBlockState(pos, state, Block.NOTIFY_ALL);
        }
    }

    record Fixture(BlockPos bottom, BlockPos top, Kind kind) {
        BlockPos anchor() { return kind == Kind.BLIND || kind == Kind.PENDANT || kind == Kind.ERYDON_PENDANT ? top : bottom; }
    }

    static @Nullable Fixture resolve(Access view, BlockPos pos) {
        BlockState state = view.state(pos);
        if (state.isAir()) return null;
        if (!state.contains(LIT) && !(state.getBlock() instanceof BlindBlock)) {
            // An extension replaces the former lantern with a chain. An old link must
            // follow that chain, but must never hop across a gap to a separate lantern.
            if (CHAIN.equals(id(state))) {
                for (int i = 1; i <= MAX_CHAIN; i++) {
                    var below = pos.down(i);
                    var next = view.state(below);
                    if (CHAIN.equals(id(next))) continue;
                    return kind(next) == Kind.LANTERN && option(next, "mount", "hanging")
                            ? new Fixture(below, below, Kind.LANTERN) : null;
                }
            } else if (PART.equals(id(state)) && value(state, "offset_y") instanceof Integer offset) {
                var owner = offset == 0 ? pos.up() : pos.down();
                var next = view.state(owner);
                if (kind(next) == Kind.LANTERN && needsPart(next, offset == 0))
                    return new Fixture(owner, owner, Kind.LANTERN);
            }
            return null;
        }
        var kind = kind(state);
        if (kind == null) return null;
        BlockPos bottom = pos.toImmutable(), top = bottom;
        if (kind != Kind.SINGLE && kind != Kind.LANTERN) {
            int mount = kind == Kind.MODERN ? mount(view, pos, state) : 0;
            if (mount < 0) return null;
            while (connected(view, bottom.down(), state, kind, mount)) bottom = bottom.down();
            while (connected(view, top.up(), state, kind, mount)) top = top.up();
        }
        return new Fixture(bottom, top, kind);
    }

    private static @Nullable Object value(BlockState state, String key) {
        Property<?> property = state.getBlock().getStateManager().getProperty(key);
        return property == null ? null : state.get(property);
    }

    private static boolean option(BlockState state, String key, String name) {
        return value(state, key) instanceof StringIdentifiable option && option.asString().equals(name);
    }

    private static boolean needsPart(BlockState state, boolean below) {
        boolean large = option(state, "size", "large");
        boolean hanging = option(state, "mount", "hanging");
        return below ? hanging || large && option(state, "mount", "wall") : large && !hanging;
    }

    private static boolean connected(Access view, BlockPos pos, BlockState source, Kind kind, int mount) {
        var next = view.state(pos);
        if (!next.isOf(source.getBlock())) return false;
        if (kind == Kind.PENDANT || kind == Kind.ERYDON_PENDANT) return true;
        if (source.get(HORIZONTAL_FACING) != next.get(HORIZONTAL_FACING)
                || value(source, "frame") != value(next, "frame")) return false;
        return kind == Kind.BLIND || kind == Kind.WALL || mount(view, pos, next) == mount;
    }

    // Erydon modern wall lights also have to share a mounting plane. FACING points
    // towards the support. A full layer or a flush face has no displacement.
    private static int mount(Access view, BlockPos pos, BlockState state) {
        var facing = state.get(HORIZONTAL_FACING);
        var support = pos.offset(facing);
        if (!view.loaded(support)) return -1;
        var layer = view.state(support);
        if (!layer.contains(Properties.LAYERS) || !id(layer).getNamespace().equals("erydon")) return 0;
        Direction face = null;
        if (id(layer).getPath().endsWith("_layer_vertical") && layer.contains(HORIZONTAL_FACING)) {
            face = layer.get(HORIZONTAL_FACING);
        } else if (id(layer).getPath().endsWith("_layer_multiface")) {
            for (var side : Direction.values()) {
                if (!Boolean.TRUE.equals(value(layer, side.asString()))) continue;
                if (face != null || !side.getAxis().isHorizontal()) return 0;
                face = side;
            }
        }
        int depth = layer.get(Properties.LAYERS);
        return depth == 8 || face == null || face == facing.getOpposite() ? 0 : 8 * face.getHorizontal() + depth;
    }

    /** The owning mods update these auxiliary cells from their own normal block callbacks. */
    private static boolean auxiliariesAllowed(Access view, Fixture fixture) {
        var pos = fixture.bottom;
        if (fixture.kind == Kind.LANTERN) {
            var state = view.state(pos);
            if (needsPart(state, true) && !view.permitted(pos.down())) return false;
            if (needsPart(state, false) && !view.permitted(pos.up())) return false;
            for (int i = 1; i <= MAX_CHAIN && CHAIN.equals(id(view.state(pos.up(i)))); i++) {
                if (!view.permitted(pos.up(i))) return false;
            }
        } else if (fixture.kind == Kind.ERYDON_PENDANT) {
            // A large lamp has eight halo cells. Shared-halo checks can read one cell further.
            for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) {
                if (!view.loaded(pos.add(x, 0, z))) return false;
            }
            for (int y = pos.getY(); y <= fixture.top.getY(); y++) {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (!view.permitted(pos.withY(y).add(x, 0, z))) return false;
                }
            }
        }
        return true;
    }

    static boolean adjustBlind(ServerPlayerEntity player, BlockPos pos, BlindBlock.Position position) {
        return !player.isSpectator() && player.canModifyBlocks()
                && apply(new Live(player.getServerWorld(), player), List.of(pos), false, position);
    }

    private static boolean active(BlockState state) {
        return state.getBlock() instanceof BlindBlock
                ? state.get(BlindBlock.POSITION) == BlindBlock.Position.RAISED : state.get(LIT);
    }

    private static BlockState target(BlockState state, boolean on, @Nullable BlindBlock.Position manual) {
        if (!(state.getBlock() instanceof BlindBlock)) return state.with(LIT, on);
        return state.with(BlindBlock.POSITION, manual != null ? manual
                : on ? BlindBlock.Position.RAISED : BlindBlock.Position.CLOSED);
    }

    // A mixed group turns on. A second switch sees the lamps' new states immediately.
    static boolean apply(Access view, List<BlockPos> anchors, @Nullable Boolean desired) {
        return apply(view, anchors, desired, null);
    }

    static boolean apply(Access view, List<BlockPos> anchors, @Nullable Boolean desired,
                         @Nullable BlindBlock.Position manual) {
        if (anchors.isEmpty() || anchors.size() > SwitchData.MAX_LIGHTS) return false;
        var before = new LinkedHashMap<BlockPos, BlockState>();
        boolean allOn = true;
        for (var link : anchors) {
            if (before.containsKey(link)) continue;
            var fixture = resolve(view, link);
            if (fixture == null || before.containsKey(fixture.bottom)) continue;
            if (manual != null && fixture.kind != Kind.BLIND) return false;
            if (!auxiliariesAllowed(view, fixture)) return false;
            for (int y = fixture.bottom.getY(); y <= fixture.top.getY(); y++) {
                var pos = fixture.bottom.withY(y);
                if (!view.permitted(pos)) return false;
                var state = view.state(pos);
                allOn &= active(state);
                before.put(pos, state);
            }
        }
        boolean on = desired == null ? !allOn : desired;
        for (var entry : before.entrySet()) {
            var pos = entry.getKey();
            var state = entry.getValue();
            var next = target(state, on, manual);
            // Oikos and Erydon pendants normally propagate after one write. Erydon
            // wall lights require writing each section. Preserve Daedalon brightness.
            var now = view.state(pos);
            if (now == next || now == state && view.set(pos, next)) continue;
            before.forEach((p, old) -> {
                if (view.state(p) != old && view.state(p) == target(old, on, manual)) view.set(p, old);
            });
            return false;
        }
        return !before.isEmpty();
    }
}
