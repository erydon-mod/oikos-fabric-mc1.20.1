package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfDoorBlock;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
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
import java.util.function.Supplier;

/** Frame and outward-swinging bookcases. Interior blocks add no geometry. */
final class OpenDoorModel extends ForwardingBakedModel {
    private static final int ALL = BookshelfDoorBlock.LEFT | BookshelfDoorBlock.RIGHT
            | BookshelfDoorBlock.TOP | BookshelfDoorBlock.BOTTOM;
    private final BookshelfModel.Panels[] frame;
    private final Mesh pull;
    private final DoorLeaves leaves;
    private final int pullCorner;
    private final List<List<BakedQuad>> preview;

    OpenDoorModel(BakedModel model, Direction front, Renderer renderer, Sprite[] tiles,
                  BakedModel handle, DoorLeaves leaves) {
        wrapped = model;
        frame = renderer == null ? null : BookshelfModel.bakeCabinet(model, renderer, tiles, true);
        pull = BookshelfModel.bakePull(handle, renderer);
        this.leaves = leaves;
        pullCorner = BookshelfDoorBlock.BOTTOM
                | (canonical(front) == front ? BookshelfDoorBlock.RIGHT : BookshelfDoorBlock.LEFT);
        preview = BookshelfModel.preview(model, handle);
    }

    // Both sides of a panel use the same physical jamb, even across reversed blocks.
    static Direction canonical(Direction front) {
        return front.getAxis() == Direction.Axis.Z ? Direction.NORTH : Direction.EAST;
    }

    @Override
    public boolean isVanillaAdapter() {
        return frame == null;
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                               Supplier<Random> random, RenderContext context) {
        int mask = world == null || pos == null || state == null ? ALL
                : BookshelfDoorBlock.frameMask(state, world, pos);
        if (mask == 0) return;
        QuadEmitter out = context.getEmitter();
        BookshelfModel.emitPanels(frame, out, pos, ALL ^ mask);
        if ((mask & pullCorner) == pullCorner) pull.outputTo(out);
        if (pos != null && state != null && leaves != null) leaves.emit(out, state, pos, mask);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction face, Random random) {
        return preview.get(ModelHelper.toFaceIndex(face));
    }
}
