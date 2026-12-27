package com.oliver.oikos.client;

import com.oliver.oikos.CofferedCeilingBlock;
import com.oliver.oikos.CofferedCeilingBlock.Mount;
import com.oliver.oikos.Oikos;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Supplier;

/** Keep the carving and the mounting hardware independent, sharing the same Synapheia tile. */
final class CofferModel extends ForwardingBakedModel {
    private final EnumMap<Mount, List<Group>> parts = new EnumMap<>(Mount.class);
    private final RenderMaterial material;
    private final Sprite[] main, inlay;

    static Identifier part(CofferedCeilingBlock coffer, Mount mount) {
        return new Identifier(Oikos.MOD_ID, "block/" + coffer.path() + mount.suffix);
    }

    CofferModel(BakedModel base, CofferedCeilingBlock coffer, Baker baker, Renderer renderer,
                Sprite[] main, Sprite[] inlay) {
        wrapped = base;
        this.main = main;
        this.inlay = inlay;
        material = renderer.materialFinder().find();
        for (var mount : Mount.values()) {
            var model = mount == Mount.NONE ? base : baker.bake(part(coffer, mount), ModelRotation.X0_Y0);
            var groups = new ArrayList<Group>();
            if (model != null) {
                collect(model, null, groups);
                for (var side : Direction.values()) collect(model, side, groups);
            }
            parts.put(mount, groups);
        }
    }

    private void collect(BakedModel model, Direction side, List<Group> groups) {
        var faces = new LinkedHashMap<Direction, List<BakedQuad>>();
        for (var quad : model.getQuads(null, side, Random.create(0))) {
            faces.computeIfAbsent(quad.getFace(), d -> new ArrayList<>()).add(quad);
        }
        faces.forEach((normal, quads) -> groups.add(new Group(normal, side, quads)));
    }

    private final class Group {
        final Direction normal, cull;
        final AtomicReferenceArray<List<BakedQuad>> tiles = new AtomicReferenceArray<>(Synapheia.TILES);

        Group(Direction normal, Direction cull, List<BakedQuad> base) {
            this.normal = normal;
            this.cull = cull;
            tiles.set(0, base);
        }

        List<BakedQuad> at(BlockPos pos) {
            int tile = Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), normal);
            var result = tiles.get(tile);
            if (result == null) {
                result = tiles.get(0).stream().map(q -> retexture(q, tile)).toList();
                tiles.set(tile, result);
            }
            return result;
        }
    }

    // Keep the UVs of mitred mouldings, dentils and rotated inlay instead of projecting a flat face.
    private BakedQuad retexture(BakedQuad quad, int tile) {
        Sprite old = quad.getSprite();
        Sprite next;
        if (old == main[0]) next = main[tile];
        else if (old == inlay[0]) next = inlay[tile];
        else return quad;
        int[] data = quad.getVertexData().clone();
        float u = (next.getMaxU()-next.getMinU()) / (old.getMaxU()-old.getMinU());
        float v = (next.getMaxV()-next.getMinV()) / (old.getMaxV()-old.getMinV());
        for (int i = 0; i < data.length; i += data.length / 4) {
            float du = Float.intBitsToFloat(data[i+4]) - old.getMinU();
            float dv = Float.intBitsToFloat(data[i+5]) - old.getMinV();
            data[i+4] = Float.floatToRawIntBits(next.getMinU() + du*u);
            data[i+5] = Float.floatToRawIntBits(next.getMinV() + dv*v);
        }
        return new BakedQuad(data, quad.getColorIndex(), quad.getFace(), next, quad.hasShade());
    }

    @Override
    public boolean isVanillaAdapter() { return false; }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos, Supplier<Random> random,
                               RenderContext context) {
        var mount = CofferedCeilingBlock.mount(world.getBlockState(pos.down()));
        emit(parts.get(Mount.NONE), pos, context, null);
        if (mount != Mount.NONE) emit(parts.get(mount), pos, context, null);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        var terrain = SodiumTerrain.current();
        if (terrain == null || state == null) return wrapped.getQuads(state, side, random);
        if (side != null) return List.of();
        var mount = CofferedCeilingBlock.mount(terrain.world.getBlockState(terrain.pos.down()));
        var result = new ArrayList<BakedQuad>(320);
        emit(parts.get(Mount.NONE), terrain.pos, null, result);
        if (mount != Mount.NONE) emit(parts.get(mount), terrain.pos, null, result);
        return result;
    }

    private void emit(List<Group> groups, BlockPos pos, RenderContext context, List<BakedQuad> result) {
        if (result != null) {
            for (var group : groups) result.addAll(group.at(pos));
        } else {
            var out = context.getEmitter();
            for (var group : groups) {
                if (group.cull != null && context.isFaceCulled(group.cull)) continue;
                for (var q : group.at(pos)) out.fromVanilla(q, material, group.cull).emit();
            }
        }
    }
}
