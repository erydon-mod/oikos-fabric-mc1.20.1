package com.oliver.oikos.client;

import com.oliver.oikos.client.PolishedGeometry.Face;
import com.oliver.oikos.client.PolishedGeometry.Point;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Supplier;

/** Bake each distinct surface once per wood and tile. Never build geometry during a chunk rebuild. */
final class PolishedModel extends ForwardingBakedModel {
    static final class Library {
        private final Sprite[] grain;
        private final RenderMaterial material;
        private final Map<Face, Surface> surfaces = new HashMap<>();
        private final Map<List<Face>, Shape> shapes = new HashMap<>();
        private final Map<List<Face>, Shape> herringboneTops = new HashMap<>();

        Library(Renderer renderer, Sprite[] grain) {
            this.grain = grain;
            material = renderer.materialFinder().blendMode(BlendMode.SOLID).find();
        }

        PolishedModel wrap(BakedModel base, BlockState state, boolean item, FloorInlay border, Library field) {
            var faces = PolishedGeometry.of(state);
            var shape = shape(faces);
            var matching = field == null ? null : withHerringbone(faces, shape, field.shape(faces));
            return new PolishedModel(base, material, shape, matching, item, border);
        }

        private synchronized Shape shape(List<Face> faces) {
            return shapes.computeIfAbsent(faces, key -> new Shape(key.stream()
                    .map(face -> surfaces.computeIfAbsent(face, this::bake)).toList()));
        }

        // Share the actual baked parquet treads, retaining polished edges and risers.
        private synchronized Shape withHerringbone(List<Face> faces, Shape timber, Shape parquet) {
            return herringboneTops.computeIfAbsent(faces, key -> {
                var parts = new ArrayList<Surface>(key.size());
                for (int i = 0; i < key.size(); i++) {
                    parts.add(key.get(i).side() == Direction.UP ? parquet.parts[i] : timber.parts[i]);
                }
                return new Shape(parts);
            });
        }

        private Surface bake(Face face) {
            Direction side = face.side();
            int dy = face.below() && side.getAxis().isHorizontal() ? -1 : 0;
            Point[] points = {face.a(), face.b(), face.c(), face.d()};
            Vector3f normal = vector(face.a(), face.b()).cross(vector(face.a(), face.c())).normalize();
            int packed = (Math.round(normal.x * 127) & 255) | (Math.round(normal.y * 127) & 255) << 8
                    | (Math.round(normal.z * 127) & 255) << 16;
            var tiles = new BakedQuad[grain.length];
            for (int tile = 0; tile < grain.length; tile++) {
                var sprite = grain[tile];
                var data = new int[32];
                for (int i = 0; i < 4; i++) {
                    Point p = points[i];
                    int v = 8*i;
                    data[v] = Float.floatToRawIntBits(p.x());
                    data[v+1] = Float.floatToRawIntBits(p.y());
                    data[v+2] = Float.floatToRawIntBits(p.z());
                    data[v+3] = -1;
                    data[v+4] = Float.floatToRawIntBits(sprite.getFrameU(16 * Synapheia.u(side, p.x(), p.z())));
                    data[v+5] = Float.floatToRawIntBits(sprite.getFrameV(16 * Synapheia.v(side, p.y()-dy, p.z())));
                    data[v+7] = packed;
                }
                tiles[tile] = new BakedQuad(data, -1, side, sprite, true);
            }
            return new Surface(side, face.cull(), dy, tiles);
        }

        private static Vector3f vector(Point a, Point b) {
            return new Vector3f(b.x()-a.x(), b.y()-a.y(), b.z()-a.z());
        }
    }

    private record Surface(Direction side, Direction cull, int dy, BakedQuad[] tiles) {
        BakedQuad at(BlockPos pos) {
            return tiles[pos == null ? 0 : Synapheia.repeatTileIndex(pos.getX(), pos.getY()+dy, pos.getZ(), side)];
        }
    }

    private static final class Shape {
        final Surface[] parts, free;
        final List<List<List<BakedQuad>>> sides = new ArrayList<>(6);
        final List<BakedQuad> preview;
        final AtomicReferenceArray<List<BakedQuad>> phases;

        Shape(List<Surface> surfaces) {
            parts = surfaces.toArray(Surface[]::new);
            free = surfaces.stream().filter(s -> s.cull == null).toArray(Surface[]::new);
            preview = general(null);
            phases = free.length == 0 ? null : new AtomicReferenceArray<>(6*6*6);
            for (Direction side : Direction.values()) {
                var group = surfaces.stream().filter(s -> s.cull == side).toList();
                var variants = new ArrayList<List<BakedQuad>>();
                if (!group.isEmpty()) {
                    for (int i = 0; i < Synapheia.TILES; i++) {
                        var quads = new ArrayList<BakedQuad>(group.size());
                        for (var surface : group) quads.add(surface.tiles[i]);
                        variants.add(List.copyOf(quads));
                    }
                }
                sides.add(variants);
            }
        }

        private List<BakedQuad> general(BlockPos pos) {
            var result = new ArrayList<BakedQuad>(free.length);
            for (var surface : free) result.add(surface.at(pos));
            return List.copyOf(result);
        }

        // A side bucket shares a single grain tile. Risers, slopes and
        // edges below the owner can each have their own projection.
        List<BakedQuad> quads(Direction side, BlockPos pos) {
            if (side != null) {
                var group = sides.get(side.ordinal());
                if (group.isEmpty()) return List.of();
                int i = pos == null ? 0 : Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), side);
                return group.get(i);
            }
            if (pos == null || phases == null) return preview;
            int index = Math.floorMod(pos.getX(),6) + 6*Math.floorMod(pos.getY(),6) + 36*Math.floorMod(pos.getZ(),6);
            var cached = phases.get(index);
            if (cached == null) phases.set(index, cached = general(pos));
            return cached;
        }
    }

    private final RenderMaterial material;
    private final Shape shape, matching;
    private final boolean item;
    private final FloorInlay border;

    private PolishedModel(BakedModel base, RenderMaterial material, Shape shape, Shape matching,
                          boolean item, FloorInlay border) {
        wrapped = base;
        this.material = material;
        this.shape = shape;
        this.matching = matching;
        this.item = item;
        this.border = border;
    }

    @Override
    public boolean isVanillaAdapter() {
        return item;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        var terrain = item ? null : SodiumTerrain.current();
        var pos = terrain == null ? null : terrain.pos;
        // A stair has its high tread in UP and the remaining faces in the general bucket.
        if (border == null || (side != border.cull && (matching == null || side != Direction.UP))) {
            return shape.quads(side, pos);
        }
        var selection = terrain == null ? border.icon : border.select(terrain.world, pos);
        var base = (matching != null && selection.carryHerringbone() ? matching : shape).quads(side, pos);
        var trim = selection.trim();
        if (side != border.cull || trim.isEmpty()) return base;
        var result = new ArrayList<BakedQuad>(base.size() + trim.size());
        result.addAll(base);
        result.addAll(trim);
        return result;
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos, Supplier<Random> random,
                               RenderContext context) {
        var out = context.getEmitter();
        var selection = border == null || border.cull != null && context.isFaceCulled(border.cull)
                ? null : border.select(world, pos);
        var finish = matching != null && selection != null && selection.carryHerringbone() ? matching : shape;
        for (var surface : finish.parts) {
            if (surface.cull == null || !context.isFaceCulled(surface.cull)) {
                out.fromVanilla(surface.at(pos), material, surface.cull).emit();
            }
        }
        if (selection != null) {
            for (var q : selection.trim()) out.fromVanilla(q, border.material(), border.cull).emit();
        }
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        var out = context.getEmitter();
        for (var surface : shape.parts) out.fromVanilla(surface.tiles[0], material, null).emit();
        if (border != null) for (var q : border.icon.trim()) out.fromVanilla(q, border.material(), null).emit();
    }
}
