package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** One model per placed cabinet orientation. No mesh construction during chunk builds. */
final class BookshelfModel extends ForwardingBakedModel {
    private static final Direction[] FACES = Direction.values();
    private final Direction front;
    private final Direction back;
    private final Books[] frontBooks;
    private final Books[] backBooks;
    private final Mesh[][] cabinet;
    private final List<List<BakedQuad>> preview;

    BookshelfModel(BakedModel frame, Direction front, Renderer renderer, Sprite[] tiles,
                   Books[] frontBooks, Books[] backBooks) {
        wrapped = frame;
        this.front = front;
        this.back = front.getOpposite();
        this.frontBooks = frontBooks;
        this.backBooks = backBooks;
        cabinet = renderer == null ? null : bakeCabinet(frame, renderer, tiles);
        preview = preview(frame, frontBooks[0].model, backBooks[1].model);
    }

    @Override
    public boolean isVanillaAdapter() {
        return cabinet == null;
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                               Supplier<Random> random, RenderContext context) {
        QuadEmitter out = context.getEmitter();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (Direction face : FACES) {
            cabinet[face.getId()][Synapheia.repeatTileIndex(x, y, z, face)].outputTo(out);
        }
        Synapheia.BookPair pair = Synapheia.books(x, y, z);
        if (visible(world, pos, front, context)) {
            frontBooks[pair.front()].mesh.outputTo(out);
        }
        if (visible(world, pos, back, context)) {
            backBooks[pair.back()].mesh.outputTo(out);
        }
    }

    private static boolean visible(BlockRenderView world, BlockPos pos, Direction side, RenderContext context) {
        if (context.hasTransform() || !context.isFaceCulled(side)) {
            return true;
        }
        // A matching rim can hide the cabinet edges but still leave its recessed books visible.
        BlockPos neighbour = pos.offset(side);
        BlockState adjacent = world.getBlockState(neighbour);
        return !Block.isShapeFullCube(adjacent.getCullingFace(world, neighbour, side.getOpposite()));
    }

    // Positionless callers (e.g. structure previews) need two complete book faces as well.
    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction face, Random random) {
        return preview.get(ModelHelper.toFaceIndex(face));
    }

    private static List<List<BakedQuad>> preview(BakedModel... parts) {
        List<List<BakedQuad>> lists = new ArrayList<>();
        Random random = Random.create(0);
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            List<BakedQuad> quads = new ArrayList<>();
            for (BakedModel part : parts) {
                quads.addAll(part.getQuads(null, ModelHelper.faceFromIndex(i), random));
            }
            lists.add(List.copyOf(quads));
        }
        return List.copyOf(lists);
    }

    record Books(BakedModel model, Mesh mesh) {
        static Books bake(BakedModel model, Renderer renderer) {
            if (renderer == null) {
                return new Books(model, null);
            }
            MeshBuilder builder = renderer.meshBuilder();
            QuadEmitter out = builder.getEmitter();
            RenderMaterial material = material(model, renderer);
            for (Face face : faces(model)) {
                out.fromVanilla(face.quad, material, face.cullFace).emit();
            }
            return new Books(model, builder.build());
        }
    }

    private static RenderMaterial material(BakedModel model, Renderer renderer) {
        return renderer.materialFinder()
                .ambientOcclusion(model.useAmbientOcclusion() ? TriState.DEFAULT : TriState.FALSE).find();
    }

    private record Face(BakedQuad quad, Direction cullFace) {}

    private static List<Face> faces(BakedModel model) {
        List<Face> faces = new ArrayList<>();
        Random random = Random.create(0);
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            Direction cull = ModelHelper.faceFromIndex(i);
            for (BakedQuad quad : model.getQuads(null, cull, random)) {
                faces.add(new Face(quad, cull));
            }
        }
        return faces;
    }

    // SynapheiaRepeatBakedModel.applySingleCellRepeat moved to bake time. Index by the
    // rotated surface normal, independently of the original quad's optional cull face.
    private static Mesh[][] bakeCabinet(BakedModel frame, Renderer renderer, Sprite[] tiles) {
        Mesh[][] meshes = new Mesh[FACES.length][tiles.length];
        RenderMaterial material = material(frame, renderer);
        MeshBuilder builder = renderer.meshBuilder();
        List<Face> all = faces(frame);
        for (Direction face : FACES) {
            List<Face> surfaces = all.stream().filter(f -> f.quad.getFace() == face).toList();
            for (int tile = 0; tile < tiles.length; tile++) {
                QuadEmitter out = builder.getEmitter();
                for (Face surface : surfaces) {
                    out.fromVanilla(surface.quad, material, surface.cullFace);
                    for (int i = 0; i < 4; i++) {
                        out.uv(i, Synapheia.u(face, out.x(i), out.z(i)), Synapheia.v(face, out.y(i), out.z(i)));
                    }
                    out.spriteBake(tiles[tile], MutableQuadView.BAKE_NORMALIZED).emit();
                }
                meshes[face.getId()][tile] = builder.build();
            }
        }
        return meshes;
    }
}
