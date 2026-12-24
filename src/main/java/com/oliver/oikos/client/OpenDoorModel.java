package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfDoorBlock;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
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
    private final DoorLeaves leaves;
    private final List<List<BakedQuad>> preview;

    OpenDoorModel(BakedModel model, Renderer renderer, Sprite[] tiles, DoorLeaves leaves) {
        this(model, renderer == null ? null : BookshelfModel.bakeCabinet(model, renderer, tiles, true), leaves);
    }

    OpenDoorModel(BakedModel model, BookshelfModel.Panels[] frame, DoorLeaves leaves) {
        wrapped = model;
        this.frame = frame;
        this.leaves = leaves;
        preview = BookshelfModel.preview(model);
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
        if (pos != null && state != null && leaves != null) leaves.emit(out, state, pos, mask);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction face, Random random) {
        return preview.get(ModelHelper.toFaceIndex(face));
    }
}
