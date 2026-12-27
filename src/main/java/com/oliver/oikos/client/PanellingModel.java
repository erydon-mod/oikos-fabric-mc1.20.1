package com.oliver.oikos.client;

import com.oliver.oikos.CorniceBlock;
import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.client.PanellingMeshes.Head;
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
    private final Head fitted;
    final Mesh body;
    private final Mesh leftEnd, rightEnd, leftJoin, rightJoin;

    PanellingModel(BakedModel fallback, PanellingMeshes library, Sprite[] timber, Sprite[] veneer,
                   String style, Direction front, PanellingBlock.Part part) {
        wrapped = fallback;
        this.library = library;
        this.timber = timber;
        this.veneer = veneer;
        this.front = front;
        fitted = switch (part) {
            case SINGLE -> style.equals("georgian") ? Head.SINGLE_GEORGIAN : Head.SINGLE;
            case TOP, CROWN -> switch (style) {
                case "georgian" -> Head.GEORGIAN;
                case "gothic" -> Head.GOTHIC;
                default -> Head.MODERN;
            };
            default -> Head.NORMAL;
        };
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

    private Head head(BlockRenderView world, BlockPos pos, Direction face, boolean flush) {
        var next = pos.offset(face);
        var neighbour = world.getBlockState(next);
        if (flush && neighbour.isOpaqueFullCube(world, next)) return Head.HIDDEN;
        if (fitted == Head.NORMAL) return Head.NORMAL;
        // At a thin inside turn the last part of the return is carried by
        // the diagonally adjacent cornice. The crossing panel gives its direction.
        boolean diagonal = neighbour.getBlock() instanceof PanellingBlock;
        if (diagonal) {
            var across = neighbour.get(PanellingBlock.FACING);
            if (across.getAxis() == face.getAxis() || neighbour.get(PanellingBlock.LAYERS) == 8) return Head.NORMAL;
            next = next.offset(across);
            neighbour = world.getBlockState(next);
        }
        if (neighbour.getBlock() instanceof CorniceBlock) {
            var fit = CorniceBlock.layout(world, next, neighbour);
            if (fit.turn() == CorniceBlock.Turn.INNER && (fit.front() == face || fit.cross() == face)) return fitted;
            if (!diagonal && fit.turn() == CorniceBlock.Turn.STRAIGHT && fit.front() == face) return fitted;
        }
        return Head.NORMAL;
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
        Head back = join ? head(world, pos, front.getOpposite(), true) : Head.NORMAL;
        Head face = join ? head(world, pos, front, layers == 8) : Head.NORMAL;
        library.sized(body, front, layers, face, back).forEach(draw);
        library.sized(l ? leftJoin : leftEnd, front, layers, face, back).forEach(draw);
        library.sized(r ? rightJoin : rightEnd, front, layers, face, back).forEach(draw);
    }
}
