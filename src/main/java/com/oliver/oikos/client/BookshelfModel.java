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
import net.minecraft.block.HorizontalFacingBlock;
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
    // Also the temporary tint indices on the two removable supports, seen from the front.
    private static final int LEFT = 1;
    private static final int RIGHT = 2;
    private static final int[] REVERSE = {0, RIGHT, LEFT, LEFT | RIGHT};
    private static final Direction[] FACES = Direction.values();
    private static final ThreadLocal<BlockPos.Mutable> PROBE = ThreadLocal.withInitial(BlockPos.Mutable::new);
    private final Direction front;
    private final Direction back;
    private final Direction left;
    private final Books[] frontBooks;
    private final Books[] backBooks;
    private final Panels[] cabinet;
    private final List<List<BakedQuad>> preview;

    BookshelfModel(BakedModel frame, Direction front, Renderer renderer, Sprite[] tiles,
                   Books[] frontBooks, Books[] backBooks) {
        wrapped = frame;
        this.front = front;
        this.back = front.getOpposite();
        this.left = front.rotateYClockwise();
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
        if (pos == null) {
            for (Panels panels : cabinet) panels.emit(out, 0, 0);
            frontBooks[0].widths[0].outputTo(out);
            backBooks[1].widths[0].outputTo(out);
            return;
        }
        int joins = connections(world, state, pos);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (Panels panels : cabinet) {
            panels.emit(out, Synapheia.repeatTileIndex(x, y, z, panels.face), joins);
        }
        Synapheia.BookPair pair = Synapheia.books(x, y, z);
        // A neighbour can leave a side view into a joined bay, even behind a solid wall.
        if (joins != 0 || visible(world, pos, front, context)) {
            frontBooks[pair.front()].widths[joins].outputTo(out);
        }
        if (joins != 0 || visible(world, pos, back, context)) {
            backBooks[pair.back()].widths[REVERSE[joins]].outputTo(out);
        }
    }

    // Read the render view at each rebuild. There is no world cache or saved connection state.
    private int connections(BlockRenderView world, BlockState state, BlockPos pos) {
        if (world == null || state == null || !state.contains(HorizontalFacingBlock.FACING)) {
            return 0;
        }
        BlockPos.Mutable probe = PROBE.get();
        BlockState a = world.getBlockState(probe.set(pos, left));
        BlockState b = world.getBlockState(probe.set(pos, left.getOpposite()));
        return (joins(state, a) ? LEFT : 0) | (joins(state, b) ? RIGHT : 0);
    }

    private boolean joins(BlockState state, BlockState other) {
        return other != null && other.isOf(state.getBlock())
                && other.get(HorizontalFacingBlock.FACING).getAxis() == front.getAxis();
    }

    private static boolean visible(BlockRenderView world, BlockPos pos, Direction side, RenderContext context) {
        if (world == null || context.hasTransform() || !context.isFaceCulled(side)) {
            return true;
        }
        // A matching rim can hide the cabinet edges but still leave its recessed books visible.
        BlockPos neighbour = PROBE.get().set(pos, side);
        BlockState adjacent = world.getBlockState(neighbour);
        return adjacent == null || !Block.isShapeFullCube(adjacent.getCullingFace(world, neighbour, side.getOpposite()));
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
                for (BakedQuad q : part.getQuads(null, ModelHelper.faceFromIndex(i), random)) {
                    quads.add(support(q) == 0 ? q :
                            new BakedQuad(q.getVertexData(), -1, q.getFace(), q.getSprite(), q.hasShade()));
                }
            }
            lists.add(List.copyOf(quads));
        }
        return List.copyOf(lists);
    }

    record Books(BakedModel model, Mesh[] widths) {
        static Books bake(BakedModel model, Direction side, Renderer renderer) {
            if (renderer == null) {
                return new Books(model, null);
            }
            MeshBuilder builder = renderer.meshBuilder();
            Mesh[] widths = new Mesh[4];
            List<Face> surfaces = faces(model);
            RenderMaterial material = material(model, renderer);
            for (int joins = 0; joins < widths.length; joins++) {
                QuadEmitter out = builder.getEmitter();
                for (Face face : surfaces) {
                    out.fromVanilla(face.quad, material, face.cullFace);
                    if (joins != 0) {
                        widen(out, side, joins);
                    }
                    out.emit();
                }
                widths[joins] = builder.build();
            }
            return new Books(model, widths);
        }

        // Map the original [3,61] opening to its new span without changing the binding UVs.
        private static void widen(QuadEmitter out, Direction side, int joins) {
            boolean alongX = side.getAxis() == Direction.Axis.Z;
            int physical = side == Direction.NORTH || side == Direction.EAST ? REVERSE[joins] : joins;
            float min = (physical & LEFT) != 0 ? 0 : 3 / 64f;
            float max = (physical & RIGHT) != 0 ? 1 : 61 / 64f;
            for (int i = 0; i < 4; i++) {
                float source = alongX ? out.x(i) : out.z(i);
                float target = min + (source * 64 - 3) / 58 * (max - min);
                out.pos(i, alongX ? target : out.x(i), out.y(i), alongX ? out.z(i) : target);
            }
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

    private static int support(BakedQuad quad) {
        int index = quad.getColorIndex();
        return index == LEFT || index == RIGHT ? index : 0;
    }

    // Each panel is baked only once per tile, shared across all four possible joins.
    private record Panels(Direction face, Mesh[] fixed, Mesh[] left, Mesh[] right) {
        void emit(QuadEmitter out, int tile, int joins) {
            if (fixed != null) fixed[tile].outputTo(out);
            if (left != null && (joins & LEFT) == 0) left[tile].outputTo(out);
            if (right != null && (joins & RIGHT) == 0) right[tile].outputTo(out);
        }
    }

    private static Panels[] bakeCabinet(BakedModel frame, Renderer renderer, Sprite[] tiles) {
        Panels[] panels = new Panels[FACES.length];
        RenderMaterial material = material(frame, renderer);
        MeshBuilder builder = renderer.meshBuilder();
        List<Face> all = faces(frame);
        for (Direction face : FACES) {
            List<Face> surfaces = all.stream().filter(f -> f.quad.getFace() == face).toList();
            panels[face.getId()] = new Panels(face,
                    bakePanel(surfaces, 0, tiles, material, builder),
                    bakePanel(surfaces, LEFT, tiles, material, builder),
                    bakePanel(surfaces, RIGHT, tiles, material, builder));
        }
        return panels;
    }

    // SynapheiaRepeatBakedModel.applySingleCellRepeat moved to bake time. Project from
    // the rotated surface normal, independently of the original quad's optional cull face.
    private static Mesh[] bakePanel(List<Face> surfaces, int part, Sprite[] tiles,
                                    RenderMaterial material, MeshBuilder builder) {
        List<Face> selected = surfaces.stream().filter(s -> support(s.quad) == part).toList();
        if (selected.isEmpty()) return null;
        Mesh[] meshes = new Mesh[tiles.length];
        for (int tile = 0; tile < tiles.length; tile++) {
            QuadEmitter out = builder.getEmitter();
            for (Face surface : selected) {
                Direction face = surface.quad.getFace();
                out.fromVanilla(surface.quad, material, surface.cullFace).colorIndex(-1);
                for (int i = 0; i < 4; i++) {
                    out.uv(i, Synapheia.u(face, out.x(i), out.z(i)), Synapheia.v(face, out.y(i), out.z(i)));
                }
                out.spriteBake(tiles[tile], MutableQuadView.BAKE_NORMALIZED).emit();
            }
            meshes[tile] = builder.build();
        }
        return meshes;
    }
}
