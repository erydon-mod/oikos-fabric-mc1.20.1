package com.oliver.oikos.client;

import com.oliver.oikos.BedroomFurniture;
import com.oliver.oikos.BlindBlock;
import com.oliver.oikos.BookshelfBlock;
import com.oliver.oikos.BookshelfDoorBlock;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.CofferedCeilingBlock;
import com.oliver.oikos.CorniceBlock;
import com.oliver.oikos.CeilingLightBlock;
import com.oliver.oikos.FourPosterBedBlock;
import com.oliver.oikos.LightFixture;
import com.oliver.oikos.JoineryBlock;
import com.oliver.oikos.OikosMixinPlugin;
import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.PictureLightBlock;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.AbstractGlassBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.PaneBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Client thread only. Discover sources via chunk palettes and edits, never by scanning around the camera. */
public final class PictureLighting {
    /** Per-client shader output in percent. Changing it never rebuilds the light grid. */
    public static int intensity = 100;

    // A four-block margin keeps the 32-block draw distance covered as the camera moves.
    private static final int RANGE = 36;
    private static final Long2ObjectOpenHashMap<Set<BlockPos>> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static final List<Lamp> ACTIVE = new ArrayList<>();
    private static final Map<BlockPos, Lamp> CACHE = new HashMap<>();
    private static final LightGrid GRID = new LightGrid();
    private static final Vector4f OFF = new Vector4f();
    private static ClientWorld owner;
    private static BlockPos centre;
    private static boolean dirty;

    private PictureLighting() {}

    static void register() {
        if (!OikosMixinPlugin.supportsPictureLights()) return;
        MirrorScene.register();
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            use(world);
            remove(chunk.getPos());
            chunk.forEachBlockMatchingPredicate(PictureLighting::lit, (pos, state) -> add(pos));
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            if (owner == world) remove(chunk.getPos());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> use(client.world));
    }

    private static void use(ClientWorld world) {
        if (owner == world) return;
        CHUNKS.clear();
        CACHE.clear();
        ACTIVE.clear();
        centre = null;
        owner = world;
        dirty = false;
    }

    static boolean lit(BlockState state) {
        if (!(state.getBlock() instanceof PictureLightBlock) || !state.get(PictureLightBlock.LIT)) return false;
        if (!state.contains(CeilingLightBlock.PART)) return true;
        return switch (state.get(CeilingLightBlock.PART)) {
            case SINGLE, BOTTOM -> true;
            case TOP, ROD -> false;
        };
    }

    private static void add(BlockPos pos) {
        CHUNKS.computeIfAbsent(ChunkPos.toLong(pos), key -> new HashSet<>()).add(pos.toImmutable());
        if (near(pos)) dirty = true;
    }

    private static boolean near(BlockPos pos) {
        return centre == null || centre.getSquaredDistance(pos) <= RANGE * RANGE;
    }

    private static void remove(ChunkPos chunk) {
        CHUNKS.remove(chunk.toLong());
        // Invalidate nearby cached blockers too, including panels in an adjacent chunk.
        if (CACHE.keySet().removeIf(p -> p.getX() >= chunk.getStartX() - 4 && p.getX() <= chunk.getEndX() + 4
                && p.getZ() >= chunk.getStartZ() - 4 && p.getZ() <= chunk.getEndZ() + 4)) dirty = true;
    }

    public static void changed(ClientWorld world, BlockPos pos, BlockState before, BlockState after) {
        if (before == after) return;
        if (lit(after)) {
            use(world);
            add(pos);
        } else if (world != owner || CHUNKS.isEmpty()) {
            return;
        } else if (lit(before)) {
            long key = ChunkPos.toLong(pos);
            var lamps = CHUNKS.get(key);
            if (lamps != null && lamps.remove(pos) && lamps.isEmpty()) CHUNKS.remove(key);
            if (near(pos)) dirty = true;
        }
        if (CACHE.isEmpty() || centre == null || centre.getSquaredDistance(pos) > 43 * 43) return;
        // Visit the neighbouring source chunks only. A chain has no emitters to invalidate.
        for (int x = (pos.getX() - 4) >> 4; x <= (pos.getX() + 4) >> 4; x++) {
            for (int z = (pos.getZ() - 4) >> 4; z <= (pos.getZ() + 4) >> 4; z++) {
                var nearby = CHUNKS.get(ChunkPos.toLong(x, z));
                if (nearby == null) continue;
                for (var p : nearby) {
                    if (Math.abs(p.getX() - pos.getX()) <= 4 && Math.abs(p.getZ() - pos.getZ()) <= 4
                            && Math.abs(p.getY() - pos.getY()) <= 5 && CACHE.remove(p) != null) dirty = true;
                }
            }
        }
        if (!lit(after)) CACHE.remove(pos);
    }

    // The first four boxes fit inline. Crowded rooms append groups of four
    // to the same record, so a fifth nearby obstacle cannot erase a wall.
    private static final float[] EMPTY = new float[0];
    record Shadows(Matrix4f data, float[] extra) {}
    record Lamp(BlockPos pos, Vec3d origin, Matrix4f data, Vector4f cone, Box bounds, Vector4f optics, float[] extra) {
        int texels() { return 6 + extra.length / 4; }
    }

    // Only called by Iris when the pack uses this uniform. The large texture stays
    // put during camera movement. Subtract in double precision before narrowing.
    static Vector4f view() {
        if (CHUNKS.isEmpty()) {
            if (!ACTIVE.isEmpty()) {
                ACTIVE.clear();
                CACHE.clear();
            }
            return OFF;
        }
        Vec3d eye = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        if (centre == null || Vec3d.of(centre).squaredDistanceTo(eye) > 9) {
            centre = BlockPos.ofFloored(eye);
            dirty = true;
        }
        if (dirty) select();
        if (ACTIVE.isEmpty()) return OFF;
        return new Vector4f((float) (eye.x - centre.getX() + 40), (float) (eye.y - centre.getY() + 40),
                (float) (eye.z - centre.getZ() + 40), ACTIVE.size());
    }

    private static void select() {
        dirty = false;
        ACTIVE.clear();
        CACHE.keySet().removeIf(p -> !near(p));
        int cx = centre.getX() >> 4, cz = centre.getZ() >> 4;
        for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz - 3; z <= cz + 3; z++) {
            var lamps = CHUNKS.get(ChunkPos.toLong(x, z));
            if (lamps == null) continue;
            for (BlockPos pos : lamps) {
                if (!near(pos)) continue;
                var lamp = CACHE.get(pos);
                if (lamp == null) {
                    BlockState state = owner.getBlockState(pos);
                    if (!lit(state)) continue;
                    lamp = describe(owner, pos, state);
                    CACHE.put(pos, lamp);
                }
                ACTIVE.add(lamp);
            }
        }
        if (ACTIVE.isEmpty()) return;
        GRID.pack(ACTIVE, centre.add(-40, -40, -40));
        LightGridTexture.upload(GRID.pixels(), LightGrid.WIDTH, GRID.height());
    }

    static Lamp describe(BlockView world, BlockPos pos, BlockState state) {
        var origin = PictureLightBlock.source(world, pos, state);
        var fixture = ((PictureLightBlock) state.getBlock()).fixture();
        Direction front = state.get(PictureLightBlock.FACING);
        boolean large = PictureLightBlock.large(state);
        var optics = optics(fixture);
        if (large) {
            optics.x *= 2;
            optics.y *= 1.25f;
            optics.z *= 1.35f;
            if (fixture == LightFixture.MODERN_PENDANT) {
                // Two parallel 112/64 bars cover a wider strip across the table.
                optics.x = .65f;
                optics.w = 12f / 64;
            } else if (fixture == LightFixture.MODERN_WALL) {
                optics.w = -6f / 64;
            } else if (fixture == LightFixture.GEORGIAN_WALL) {
                optics.w *= 2;
            }
        }
        var cone = profile(fixture, large);
        double depth = PictureLightBlock.sourceDepth(state);
        if (fixture == LightFixture.MODERN_PICTURE && PictureLightBlock.extension(state) > 0) {
            cone.x = -.32f; // aim at the face on the plinth, not the wall behind it
        }
        if (fixture.mount == LightFixture.Mount.WALL) {
            // A fitting can sit at the lip or inside a niche. The back of
            // the wash stays on the stone while the aperture moves.
            var wall = pos.offset(front.getOpposite());
            double niche = Math.max(alcoveDepth(world.getBlockState(wall), front),
                    alcoveDepth(world.getBlockState(wall.down()), front));
            if (niche > 0) depth += Math.max(0, niche - PictureLightBlock.inset(world, pos, state));
        }
        var bounds = bounds(origin, front, fixture, optics, cone, depth);
        var shadows = shadows(world, origin, front, fixture, bounds, depth);
        if (fixture.mount == LightFixture.Mount.WALL) {
            // Include the carved field behind the panel's bounding plane.
            bounds = bounds.stretch(-front.getOffsetX() * .14, 0, -front.getOffsetZ() * .14);
        }
        return new Lamp(pos, origin, shadows.data, cone, bounds, optics, shadows.extra);
    }

    static Vector4f profile(LightFixture fixture) {
        return profile(fixture, false);
    }

    static Vector4f profile(LightFixture fixture, boolean large) {
        if (large && fixture.flames != null) return switch (fixture) {
            // One radial calculation per fitting. The desk tripod uses the
            // effective radius of its central flame and two outboard tapers.
            case GOTHIC_DESK -> new Vector4f(11.5f/64, 2.25f, .21f, -5.2f);
            case GOTHIC_WALL -> new Vector4f(22f/64, 2.75f, .21f, -4.8f);
            case GOTHIC_PENDANT -> new Vector4f(63.84f/64, 3.875f, .71f, -7.8f);
            default -> throw new IllegalArgumentException(fixture.id);
        };
        // A negative W distinguishes a radial candle from the two cone axes.
        var flames = fixture.flames;
        if (flames != null) return new Vector4f((float) flames.halfSpan() / 64, fixture.reach, flames.softness(), -flames.power());
        float reach = fixture.reach;
        float span = fixture.spread * fixture.aspect;
        float spread = fixture.spread;
        if (large) {
            // Keep receiver tests inside the shadow grid's four-block wall
            // and five-block vertical invalidation margins.
            float limit = fixture.mount == LightFixture.Mount.WALL ? 3.95f : 5f;
            reach = Math.copySign(Math.min(limit, Math.abs(reach) * 1.25f), reach);
            span *= 1.1f;
            spread *= fixture == LightFixture.MODERN_PENDANT ? 1.45f : 1.1f;
        }
        return new Vector4f(fixture.slope, reach, 1 / span, 1 / spread);
    }

    // Half-length of the opening, diffuser radius, output and height relative
    // to the main aperture. With no diffuser W is available for twin-aperture
    // centres, positive along depth (pendant) or negative across (sconce).
    static Vector4f optics(LightFixture fixture) {
        return switch (fixture) {
            // Use one source at the bulb, with soft spill centred on the fabric or glass.
            case GEORGIAN_TABLE -> new Vector4f(0, 1.8f, 1.4f, .02f);
            case MODERN_TABLE -> new Vector4f(0, 1.6f, 1.12f, .065f);
            case GOTHIC_TABLE -> new Vector4f(0, 1.7f, 1.35f, .04f);
            case GEORGIAN_WALL -> new Vector4f(0, 1.65f, 1.5f, -.085f);
            case GEORGIAN_PENDANT -> new Vector4f(0, 2.3f, .85f, -.125f);
            case GEORGIAN_FLUSH -> new Vector4f(0, 1.4f, .6f, .075f);
            case MODERN_PENDANT -> new Vector4f(.65f, 0, 0, 0);
            case GEORGIAN_PICTURE -> new Vector4f(.225f, 0, 0, 0);
            case MODERN_PICTURE -> new Vector4f(.20f, 0, 0, 0);
            case GEORGIAN_DESK -> new Vector4f(.13f, 0, 0, 0);
            case MODERN_DESK -> new Vector4f(.06f, 0, 0, 0);
            default -> new Vector4f(0f);
        };
    }

    static Box bounds(Vec3d origin, Direction facing, LightFixture fixture) {
        return bounds(origin, facing, fixture, optics(fixture), profile(fixture), fixture.sourceDepth / 64);
    }

    private static Box bounds(Vec3d origin, Direction facing, LightFixture fixture, Vector4f optics,
                              Vector4f cone, double depth) {
        float reach = cone.y;
        // Clip to the front plane before gathering occluders. A recessed light
        // and its supporting panel can share a voxel.
        boolean picture = fixture == LightFixture.GEORGIAN_PICTURE;
        boolean wall = fixture.mount == LightFixture.Mount.WALL;
        double radius = picture ? 1.65 + optics.x : fixture.flames != null ? reach : Math.min(3.5, Math.abs(reach)
                * (1 / Math.min(cone.z, cone.w) + Math.abs(cone.x)) + .1 + optics.x + Math.abs(optics.w));
        radius = Math.max(radius, optics.y);
        double shift = optics.y > 0 ? optics.w : 0;
        double low = fixture.flames != null ? -radius : Math.min(reach, shift - optics.y);
        double high = Math.max(reach, shift + optics.y);
        double back = wall ? -depth : -radius;
        double front = picture ? .38 : radius;
        int dx = facing.getOffsetX(), dz = facing.getOffsetZ();
        return new Box(dx == 0 ? -radius : dx * back, low, dz == 0 ? -radius : dz * back,
                dx == 0 ? radius : dx * front, high, dz == 0 ? radius : dz * front).offset(origin);
    }

    static Matrix4f volume(BlockView world, Vec3d origin, Direction facing, LightFixture fixture) {
        return shadows(world, origin, facing, fixture, bounds(origin, facing, fixture), fixture.sourceDepth / 64).data;
    }

    static Shadows shadows(BlockView world, Vec3d origin, Direction facing, LightFixture fixture, Box bounds, double depth) {
        boolean wall = fixture.mount == LightFixture.Mount.WALL;
        double back = -depth;
        var boxes = new ArrayList<Box>();
        BlockPos.stream(bounds).forEach(pos -> {
            BlockState state = world.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof AbstractGlassBlock || state.getBlock() instanceof PaneBlock) return;
            var id = Registries.BLOCK.getId(state.getBlock());
            if (isAlcove(id) && state.contains(PictureLightBlock.FACING)) {
                alcoveShadows(state, pos, boxes, bounds, origin);
                return;
            }
            if (state.getBlock() instanceof PictureLightBlock light && light.fixture() == LightFixture.MODERN_TABLE) {
                // The bronze cube is opaque even when the lamp is off. Keep its
                // chamfer outside the volume so the bevel still catches light.
                double foot = pos.getY() - PictureLightBlock.deskDrop64(world, pos) / 64.0;
                boolean large = PictureLightBlock.large(state);
                double x = pos.getX() + .5, z = pos.getZ() + .5, r = (large ? 11.81 : 7.81) / 64;
                double top = (large ? 24.19 : 16.19) / 64;
                addBox(boxes, bounds, origin, new Box(x-r, foot+.57/64, z-r, x+r, foot+top, z+r));
                return;
            }
            var shape = state.getBlock() instanceof BlindBlock ? BlindBlock.shadow(state)
                    : state.getCollisionShape(world, pos);
            if (shape.isEmpty()) return;
            if (state.getBlock() instanceof BedroomFurniture) {
                // A single envelope would block the air over the mattress and
                // across the kneehole. Inset the solid cores inside the carved
                // faces, keeping the shared edges of adjacent cells closed.
                double inset = state.getBlock() instanceof FourPosterBedBlock ? 3 / 64.0 : 1 / 64.0;
                shape.forEachBox((x0, y0, z0, x1, y1, z1) -> {
                    double dx = Math.min(inset, (x1 - x0) / 4);
                    double dy = Math.min(inset, (y1 - y0) / 4);
                    double dz = Math.min(inset, (z1 - z0) / 4);
                    addBox(boxes, bounds, origin, new Box(
                            x0 == 0 ? 0 : x0 + dx, y0 == 0 ? 0 : y0 + dy, z0 == 0 ? 0 : z0 + dz,
                            x1 == 1 ? 1 : x1 - dx, y1 == 1 ? 1 : y1 - dy, z1 == 1 ? 1 : z1 - dz).offset(pos));
                });
                return;
            }
            // The gaps in a doorway, arch or tilted blind must stay open
            // to light. A bounding box would cast one solid rectangular shadow.
            if (BookshelfDoorBlock.isOpen(state) || state.getBlock() instanceof CorniceBlock
                    || state.getBlock() instanceof BlindBlock || state.getBlock() instanceof JoineryBlock) {
                shape.forEachBox((x0, y0, z0, x1, y1, z1) -> addBox(boxes, bounds, origin,
                        new Box(x0, y0, z0, x1, y1, z1).offset(pos)));
                return;
            }
            Box box = shape.getBoundingBox().offset(pos);
            if (isSculpture(id)) {
                box = sculptureCore(box);
            } else if (state.getBlock() instanceof CabinetBlock cabinet) {
                // The collision plane is outside the carved door. Keep the
                // back opaque but let rays reach recessed panels and contents.
                boolean exposed = state.get(CabinetBlock.OPEN) || cabinet.style().equals("glazed");
                box = recess(box, state.get(CabinetBlock.FACING), exposed ? .9375 : .1875);
            } else if (state.getBlock() instanceof BookshelfDoorBlock) {
                // The solid rear board sits just inside the back of the leaf.
                var front = state.get(BookshelfBlock.FACING);
                box = recess(recess(box, front, 13.5/64), front.getOpposite(), .75/64);
            } else if (state.getBlock() instanceof BookshelfBlock) {
                // At a shallow door the two back boards sit on different planes.
                // The full shelf's end board closes the diagonal path between them.
                var axis = state.get(BookshelfBlock.FACING).getAxis();
                for (var side : Direction.values()) {
                    if (side.getAxis() == axis) continue;
                    if (world.getBlockState(pos.offset(side)).getBlock() instanceof BookshelfDoorBlock) {
                        addBox(boxes, bounds, origin, recess(box, side.getOpposite(), 61.0 / 64));
                    }
                }
                box = axis == Direction.Axis.X ? box.contract(.4, 0, 0) : box.contract(0, 0, .4);
            } else if (state.getBlock() instanceof CofferedCeilingBlock) {
                // Stop an uplighter at the deck, leaving the carved recess visible.
                // A whole run still merges to one shadow box.
                box = recess(box, Direction.DOWN, 3.0/16);
            } else if (state.getBlock() instanceof PanellingBlock) {
                // Recessed wood inside the collision plane can receive light. Leave
                // the solid core as a blocker, even on an eighth-depth panel.
                double inset = Math.min(.14, .058 * state.get(PanellingBlock.LAYERS));
                box = state.get(PanellingBlock.FACING).getAxis() == Direction.Axis.X
                        ? box.contract(inset, 0, 0) : box.contract(0, 0, inset);
            }
            addBox(boxes, bounds, origin, box);
        });
        // Merge contiguous strips before packing. Most rooms then fit inline.
        if (boxes.size() > 4) {
            for (var axis : Direction.Axis.values()) merge(boxes, axis);
        }
        boxes.sort(Comparator.comparingDouble(box -> box.squaredMagnitude(Vec3d.ZERO)));
        // The panel's bounding plane touches the moulding. Illuminate the
        // recessed field too, stopping at the panel midplane on thin walls.
        float tag = facing.getHorizontal() + 1;
        if (wall) {
            var support = world.getBlockState(BlockPos.ofFloored(origin.offset(facing, back - 1.0 / 64)));
            if (support.getBlock() instanceof PanellingBlock) {
                depth += Math.min(8.5, 4 * support.get(PanellingBlock.LAYERS)) / 64;
            }
            // Pack two blocks of depth into the fractional part. An extended
            // arm over an alcove must never carry into the next facing.
            if (fixture != LightFixture.GEORGIAN_PICTURE) tag += 4;
            tag += (float) (depth * .5);
        } else {
            tag += 8;
        }
        Matrix4f data = new Matrix4f().zero().m03(tag);
        float[] extra = boxes.size() <= 4 ? EMPTY : new float[((boxes.size() - 1) / 4) * 12];
        double scale = wall ? 1 : .5;
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            float x = pack(b.minX, b.maxX), y = pack(b.minY * scale, b.maxY * scale), z = pack(b.minZ, b.maxZ);
            if (i < 4) {
                data.set(1, i, x).set(2, i, y).set(3, i, z);
            } else {
                int at = (i / 4 - 1)*12 + i % 4;
                extra[at] = x;
                extra[at + 4] = y;
                extra[at + 8] = z;
            }
        }
        return new Shadows(data, extra);
    }

    static boolean isSculpture(Identifier id) {
        if (!id.getNamespace().equals("daedalon")) return false;
        String name = id.getPath();
        return name.endsWith("_bust") || name.endsWith("_statue") || name.startsWith("statue_");
    }

    static Box sculptureCore(Box box) {
        // Daedalon renders an OBJ inside the selection volume. A solid
        // bounding box shadows the face before the ray reaches the mesh.
        return box.contract(.30 * box.getXLength(), .20 * box.getYLength(), .30 * box.getZLength());
    }

    // Erydon's inner lining is at 6.60/16 from the rear. Leave a small
    // allowance for carving and quantisation, as with the panelled walls.
    private static final double ALCOVE_DEPTH = 10.0 / 16;

    private static boolean isAlcove(Identifier id) {
        return id.getNamespace().equals("erydon") && id.getPath().contains("_alcove_");
    }

    private static double alcoveDepth(BlockState state, Direction front) {
        if (!state.contains(PictureLightBlock.FACING) || state.get(PictureLightBlock.FACING) != front) return 0;
        // The timber lining sits four model units from the rear.
        if (state.getBlock() instanceof JoineryBlock frame && frame.form.equals("alcove")) return 60 / 64.;
        return isAlcove(Registries.BLOCK.getId(state.getBlock())) ? ALCOVE_DEPTH : 0;
    }

    private static void alcoveShadows(BlockState state, BlockPos pos, ArrayList<Box> boxes, Box bounds, Vec3d origin) {
        String span = "single", part = "single";
        for (var entry : state.getEntries().entrySet()) {
            switch (entry.getKey().getName()) {
                case "span" -> span = entry.getValue().toString();
                case "part" -> part = entry.getValue().toString();
            }
        }
        alcoveShadows(new Box(pos), state.get(PictureLightBlock.FACING), span, part, boxes, bounds, origin);
    }

    static void alcoveShadows(Box cell, Direction front, String span, String part,
                              ArrayList<Box> boxes, Box bounds, Vec3d origin) {
        // One shared back and only the outer jambs. The collision box
        // otherwise spans all three bays, including the empty opening.
        addBox(boxes, bounds, origin, recess(cell, front, ALCOVE_DEPTH));
        double width = span.equals("left") || span.equals("right") ? 1.0/16 : .4/16;
        if (span.equals("single") || span.endsWith("left")) {
            addBox(boxes, bounds, origin, recess(cell, front.rotateYCounterclockwise(), 1 - width));
        }
        if (span.equals("single") || span.endsWith("right")) {
            addBox(boxes, bounds, origin, recess(cell, front.rotateYClockwise(), 1 - width));
        }
        if (part.equals("single") || part.equals("top")) {
            addBox(boxes, bounds, origin, recess(cell, Direction.DOWN, 15.25/16));
        }
    }

    private static Box recess(Box box, Direction front, double depth) {
        return box.shrink(front.getOffsetX() * depth, front.getOffsetY() * depth, front.getOffsetZ() * depth);
    }

    private static void addBox(ArrayList<Box> boxes, Box bounds, Vec3d origin, Box box) {
        if (box.intersects(bounds)) boxes.add(box.intersection(bounds).offset(-origin.x, -origin.y, -origin.z));
    }

    private static void merge(List<Box> boxes, Direction.Axis axis) {
        var b = Direction.Axis.values()[(axis.ordinal() + 1) % 3];
        var c = Direction.Axis.values()[(axis.ordinal() + 2) % 3];
        boxes.sort(Comparator.<Box>comparingDouble(box -> box.getMin(b)).thenComparingDouble(box -> box.getMax(b))
                .thenComparingDouble(box -> box.getMin(c)).thenComparingDouble(box -> box.getMax(c))
                .thenComparingDouble(box -> box.getMin(axis)));
        int out = 0;
        Box run = boxes.get(0);
        for (int i = 1; i < boxes.size(); i++) {
            Box next = boxes.get(i);
            if (run.getMax(axis) == next.getMin(axis) && run.getMin(b) == next.getMin(b)
                    && run.getMax(b) == next.getMax(b) && run.getMin(c) == next.getMin(c) && run.getMax(c) == next.getMax(c)) {
                run = run.union(next);
            } else {
                boxes.set(out++, run);
                run = next;
            }
        }
        boxes.set(out++, run);
        boxes.subList(out, boxes.size()).clear();
    }

    // Two 11-bit coordinates in one exactly representable float, decoded by picture_light.glsl.
    static float pack(double min, double max) {
        return (float) (Math.floor((min + 4) * 256) * 2048 + Math.ceil((max + 4) * 256));
    }
}
