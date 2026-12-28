package com.oliver.oikos.client;

import com.oliver.oikos.BlindBlock;
import com.oliver.oikos.JoineryBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.List;
import java.util.function.Supplier;

/** Neighbours select references to shared static meshes. No entities, timers or rebuilds on tick. */
final class JoineryModel extends ForwardingBakedModel {
    private final FurnitureMeshes library;
    private final BlockState state;
    private final Sprite[] boards, inlay;
    private final Mesh[] parts;
    private final List<BakedQuad> icon;

    JoineryModel(BakedModel fallback, FurnitureMeshes library, BlockState state, boolean item,
                 Sprite[] boards, Sprite[] inlay) {
        wrapped = fallback;
        this.library = library;
        this.boards = boards;
        this.inlay = inlay;
        this.state = state;
        int front = (item ? Direction.NORTH : state.get(HorizontalFacingBlock.FACING)).getHorizontal();
        if (state.getBlock() instanceof JoineryBlock frame) {
            parts = new Mesh[16];
            for (int i = 0; i < parts.length; i++)
                parts[i] = library.group(frame.style + "_" + frame.form + "/" + i)[front];
        } else {
            String position = item ? "tilted" : state.get(BlindBlock.POSITION).asString();
            parts = new Mesh[]{library.group("blind/" + position + "1")[front],
                    library.group("blind/" + position + "0")[front]};
        }
        icon = item ? List.copyOf(bake(null)) : null;
    }

    @Override public boolean isVanillaAdapter() { return icon != null; }
    @Override public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        emit(null, null, context.getEmitter(), null);
    }
    @Override public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                                         Supplier<Random> random, RenderContext context) {
        emit(world, pos, context.getEmitter(), null);
    }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        if (side != null) return List.of();
        return icon != null ? icon : bake(SodiumTerrain.current());
    }

    private List<BakedQuad> bake(SodiumTerrain terrain) {
        var result = new SodiumTerrain.Quads(terrain, 128);
        emit(terrain == null ? null : terrain.world, terrain == null ? null : terrain.pos,
                result.editor(library.renderer), result);
        return result;
    }

    private void emit(BlockRenderView world, BlockPos pos, QuadEmitter out, SodiumTerrain.Quads result) {
        int mask = parts.length == 2 ? BlindBlock.head(world, pos, state) ? 0 : 1
                : JoineryBlock.mask(world, pos, state);
        parts[mask].forEach(q -> {
            out.copyFrom(q);
            int tile = pos == null ? 0 : Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), q.lightFace());
            var sprite = (q.tag() == FurnitureMeshes.INLAY ? inlay : boards)[tile];
            out.spriteBake(sprite, 0);
            if (result == null) out.emit();
            else result.add(out, sprite);
        });
    }
}
