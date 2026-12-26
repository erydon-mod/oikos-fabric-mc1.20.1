package com.oliver.oikos.client;

import com.oliver.oikos.PanellingBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** A lining is a static terrain mesh. Each block owns exactly half of a shared stile. */
final class PanellingModel extends ForwardingBakedModel {
    private final PanellingMeshes library;
    private final Sprite[] timber, veneer;
    private final Direction front, left;
    final Mesh body;
    private final Mesh leftEnd, rightEnd, leftJoin, rightJoin;

    PanellingModel(BakedModel fallback, PanellingMeshes library, Sprite[] timber, Sprite[] veneer,
                   String style, Direction front, PanellingBlock.Part part) {
        wrapped = fallback;
        this.library = library;
        this.timber = timber;
        this.veneer = veneer;
        this.front = front;
        left = front.rotateYClockwise();
        int facing = front.getHorizontal();
        String prefix = style + "/" + part.asString() + "/";
        body = library.group(prefix + "body")[facing];
        leftEnd = library.group(prefix + "left")[facing];
        rightEnd = library.group(prefix + "right")[facing];
        leftJoin = library.group(prefix + "join_left")[facing];
        rightJoin = library.group(prefix + "join_right")[facing];
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                               Supplier<Random> random, RenderContext context) {
        emit(world, state, pos, context.getEmitter(), null);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        if (state == null) return wrapped.getQuads(null, side, random);
        if (side != null) return List.of();
        var terrain = SodiumTerrain.current();
        var result = new SodiumTerrain.Quads(terrain, 512);
        emit(terrain == null ? null : terrain.world, state, terrain == null ? null : terrain.pos,
                result.editor(library.renderer), result);
        return result;
    }

    private static boolean covered(BlockRenderView world, BlockPos pos, Direction face) {
        var next = pos.offset(face);
        return world.getBlockState(next).isOpaqueFullCube(world, next);
    }

    // Both Indigo / Indium and the Sodium 0.5 worker use the same board selection.
    private void emit(BlockRenderView world, BlockState state, BlockPos pos, QuadEmitter out, SodiumTerrain.Quads result) {
        boolean inlay = state == null || PanellingBlock.inlay(state);
        Consumer<QuadView> draw = q -> {
            boolean accent = q.tag() == FurnitureMeshes.INLAY;
            if (accent && !inlay) return;
            int tile = pos == null ? 0 : Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), q.lightFace());
            Sprite texture = (accent ? veneer : timber)[tile];
            out.copyFrom(q).spriteBake(texture, 0);
            if (result == null) out.emit();
            else result.add(out, texture);
        };
        int layers = state == null ? 1 : state.get(PanellingBlock.LAYERS);
        boolean join = world != null && state != null && pos != null;
        boolean l = join && Synapheia.joinsPanel(state, world.getBlockState(pos.offset(left)));
        boolean r = join && Synapheia.joinsPanel(state, world.getBlockState(pos.offset(left.getOpposite())));
        // The anchored face always touches a cell boundary. The growing
        // face only reaches its neighbour once the panel is eight layers deep.
        boolean hideBack = join && covered(world, pos, front.getOpposite());
        boolean hideFront = join && layers == 8 && covered(world, pos, front);
        library.sized(body, front, layers, hideFront, hideBack).forEach(draw);
        library.sized(l ? leftJoin : leftEnd, front, layers, hideFront, hideBack).forEach(draw);
        library.sized(r ? rightJoin : rightEnd, front, layers, hideFront, hideBack).forEach(draw);
    }
}
