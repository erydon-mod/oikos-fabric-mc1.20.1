package com.oliver.oikos.client;

import com.oliver.oikos.WindowBlock;
import com.oliver.oikos.WindowBlock.Glass;
import com.oliver.oikos.WindowBlock.SillSide;
import com.oliver.oikos.WindowFrenchGeorgianBlock;
import com.oliver.oikos.WindowFrenchGeorgianBlock.Piece;
import com.oliver.oikos.WindowGothicBlock;
import com.oliver.oikos.WindowGothicBlock.Wing;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.oliver.oikos.WindowBlock.*;

/** Static, pre-cut shells. Only row, orientation and surface selection depend on the world. */
final class WindowModel extends ForwardingBakedModel {
    private static final int STRAIGHT = 0, LEFT = 1, RIGHT = 2, BASE = 3;

    static final class Library extends FurnitureMeshes {
        private final Sprite silver;
        private final RenderMaterial solid;
        private final Map<WindowBlock, WindowModel> models = new HashMap<>();
        private final Map<String, Mesh[][]> components = new HashMap<>();

        Library(Renderer renderer, Sprite glass, Sprite lead, Sprite silver) {
            super(renderer, "/assets/oikos/windows/meshes.bin.gz", glass, lead);
            this.silver = silver;
            solid = renderer.materialFinder().blendMode(BlendMode.SOLID).find();
            MirrorShader.glass(glass);
            MirrorShader.silver(silver);
        }

        synchronized WindowModel wrap(BakedModel model, WindowBlock window, boolean item, Sprite[] timber) {
            if (item) return new WindowModel(model, this, window, timber, true);
            return models.computeIfAbsent(window, key -> new WindowModel(model, this, key, timber, false));
        }

        // Resolve component names once, outside the chunk workers.
        Mesh[][] parts(String path, boolean mitres, boolean base) {
            return components.computeIfAbsent(path, name -> {
                Mesh[][] table = new Mesh[6][];
                for (int row = 0; row <= (base ? 1 : 0); row++) {
                    var key = row == 0 ? name : name + "_base";
                    table[row * BASE] = group(key);
                    if (mitres) {
                        table[row * BASE + LEFT] = group(key + "_left");
                        table[row * BASE + RIGHT] = group(key + "_right");
                    }
                }
                return table;
            });
        }
    }

    private final Library library;
    private final WindowBlock window;
    private final Sprite[] timber;
    private final Mesh[][] head, lower, middle, rail, sill, inward, post, topPost;
    private final Mesh[][][] single, multi, upper, edge, topRail;
    private final Mesh[][] bareFoot, singleFoot, inwardFoot, outwardFoot;
    private final Mesh icon;
    private final List<BakedQuad> itemQuads;

    private WindowModel(BakedModel fallback, Library library, WindowBlock window, Sprite[] timber, boolean item) {
        this.wrapped = fallback;
        this.library = library;
        this.window = window;
        this.timber = timber;
        String path = "window/" + window.style + "/";
        boolean gothic = window instanceof WindowGothicBlock;
        head = library.parts(path + (gothic ? "head" : "closed_upper_single"), true, true);
        lower = library.parts(path + (gothic ? "lower" : "closed_lower_single"), true, true);
        rail = library.parts(path + "rail", true, false);
        sill = library.parts(path + "sill", true, false);
        inward = library.parts(path + "sill_in", true, false);
        post = library.parts(path + (gothic ? "post" : "open_corner_post"), false, true);
        topPost = gothic ? null : library.parts(path + "open_corner_post_top", false, true);
        single = pair(path + (gothic ? "single" : "open_lower_single"), true);
        multi = pair(path + (gothic ? "multi" : "open_lower_multi"), true);
        bareFoot = feet(path, "");
        singleFoot = feet(path, "_single");
        inwardFoot = feet(path, "_in");
        outwardFoot = feet(path, "_out");
        topRail = gothic ? pair(path + "top_rail", false) : null;
        middle = gothic ? null : library.parts(path + "open_upper_single_mid", true, false);
        upper = gothic ? null : pair(path + "open_upper_single", true);
        edge = gothic ? null : pair(path + "open_upper_single_edge", true);
        icon = item ? library.group(path + "icon")[Direction.NORTH.getHorizontal()] : null;
        itemQuads = item ? List.copyOf(bake(null, null)) : null;
    }

    private Mesh[][][] pair(String path, boolean base) {
        return new Mesh[][][]{library.parts(path + "_lh", false, base), library.parts(path + "_rh", false, base)};
    }

    private Mesh[][] feet(String path, String suffix) {
        return new Mesh[][]{library.group(path + "sill_lh" + suffix), library.group(path + "sill_rh" + suffix)};
    }

    @Override public boolean isVanillaAdapter() { return icon != null; }

    @Override public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        new Draw(null, null, context.getEmitter(), null, null).draw(null);
    }

    @Override public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                                         Supplier<Random> random, RenderContext context) {
        new Draw(world, pos, context.getEmitter(), null, null).draw(state);
    }

    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        if (side != null) return List.of();
        if (itemQuads != null) return itemQuads;
        var terrain = SodiumTerrain.current();
        return terrain != null && terrain.translucent ? terrain.glass : bake(state, terrain);
    }

    private List<BakedQuad> bake(BlockState state, SodiumTerrain terrain) {
        var result = new SodiumTerrain.Quads(terrain, 160);
        var glass = terrain == null ? result : terrain.glass;
        new Draw(terrain == null ? null : terrain.world, terrain == null ? null : terrain.pos,
                result.editor(library.renderer), result, glass).draw(state);
        return result;
    }

    private final class Draw implements Consumer<QuadView> {
        private final BlockRenderView world;
        private final BlockPos pos;
        private final QuadEmitter out;
        private final SodiumTerrain.Quads opaque;
        private final List<BakedQuad> transparent;
        private Glass glass = Glass.NORMAL;
        private SillSide ledge;
        private Direction facing, outside;
        private int end;

        Draw(BlockRenderView world, BlockPos pos, QuadEmitter out,
             SodiumTerrain.Quads opaque, List<BakedQuad> transparent) {
            this.world = world;
            this.pos = pos;
            this.out = out;
            this.opaque = opaque;
            this.transparent = transparent;
        }

        void draw(BlockState state) {
            if (icon != null) {
                icon.forEach(this);
                return;
            }
            if (state == null) state = window.getDefaultState();
            glass = state.get(GLASS);
            ledge = state.get(SILL_SIDE);
            facing = state.get(FACING);
            var second = secondaryFacing(state);
            end = second == null ? STRAIGHT : second == facing.rotateYClockwise() ? RIGHT : LEFT;
            if (window instanceof WindowGothicBlock) {
                var row = WindowGothicBlock.layout(state, world, pos);
                gothic(row, state.get(OPEN));
                if (second != null) {
                    turn(second);
                    gothic(row, state.get(OPEN));
                }
            } else {
                var row = WindowFrenchGeorgianBlock.renderLayout(state, world, pos);
                georgian(state, WindowFrenchGeorgianBlock.primaryPiece(state, row), row.bottom());
                if (second != null) {
                    turn(second);
                    georgian(state, WindowFrenchGeorgianBlock.cornerPiece(state, row), row.bottom());
                }
            }
        }

        private void turn(Direction second) {
            facing = second;
            end = end == LEFT ? RIGHT : LEFT;
        }

        private void emit(Mesh[][] parts, int index) {
            parts[index][facing.getHorizontal()].forEach(this);
        }

        private void bottom(boolean closed) {
            if (ledge == SillSide.NONE) {
                if (closed) emit(rail, end);
            } else emit(ledge == SillSide.INWARD ? inward : sill, end);
        }

        private void foot(int wing, boolean one) {
            emit(switch (ledge) {
                case OUTWARD -> outwardFoot;
                case INWARD -> inwardFoot;
                case NONE -> one ? singleFoot : bareFoot;
            }, wing);
        }

        private void gothic(WindowGothicBlock.Layout row, boolean open) {
            outside = facing;
            if (row.top()) {
                emit(head, end + (row.bottom() && ledge != SillSide.NONE ? BASE : 0));
                if (row.topRail() != Wing.NONE) emit(topRail[row.topRail() == Wing.LH ? 0 : 1], STRAIGHT);
            } else if (!open) {
                emit(lower, end + (row.bottom() ? BASE : 0));
            } else if (row.wing() != Wing.NONE) {
                int wing = row.wing() == Wing.LH ? 0 : 1;
                outside = wing == 0 ? facing.rotateYCounterclockwise() : facing.rotateYClockwise();
                emit((row.single() ? single : multi)[wing], row.bottom() ? BASE : 0);
                if (row.bottom()) foot(wing, row.single());
            } else if (end == LEFT) emit(post, row.bottom() && ledge != SillSide.NONE ? BASE : 0);
            if (row.bottom()) bottom(!open && !row.top());
        }

        private void georgian(BlockState state, Piece piece, boolean bottom) {
            boolean open = state.get(OPEN);
            boolean top = piece.single() == Piece.UPPER_SINGLE;
            int offset = bottom ? BASE : 0;
            outside = facing;
            if (!open) {
                emit(top ? head : lower, offset + end);
            } else if (end != STRAIGHT) {
                if (top) emit(middle, end);
                if (end == LEFT) emit(top ? topPost : post, ledge != SillSide.NONE ? offset : 0);
            } else if (piece == Piece.UPPER_MULTI_MID || piece == Piece.LOWER_MULTI_MID) {
                if (top) emit(middle, STRAIGHT);
            } else {
                boolean one = piece == piece.single();
                boolean left = one ? state.get(WindowFrenchGeorgianBlock.HINGE) == DoorHinge.LEFT
                        : piece == Piece.UPPER_MULTI_LH || piece == Piece.LOWER_MULTI_LH;
                outside = left ? facing.rotateYCounterclockwise() : facing.rotateYClockwise();
                int wing = left ? 0 : 1;
                emit((top ? one ? upper : edge : one ? single : multi)[wing], offset);
                if (bottom) foot(wing, one);
            }
            if (bottom) bottom(!open);
        }

        @Override public void accept(QuadView q) {
            int tag = q.tag();
            int kind = tag & 255;
            Sprite sprite;
            out.copyFrom(q).tag(0);
            if (kind == FurnitureMeshes.WOOD) {
                int tile = pos == null ? 0 : Synapheia.repeatTileIndex(pos.getX() + (byte)(tag >> 8),
                        pos.getY() + (byte)(tag >> 16), pos.getZ() + (byte)(tag >> 24), q.lightFace());
                sprite = timber[tile];
                out.spriteBake(sprite, 0);
            } else if (kind == FurnitureMeshes.GLASS) {
                // The fanlight stays fixed when the lower pane swings into the room.
                Direction face = q.lightFace();
                Direction coating = facing != null && face.getAxis() == facing.getAxis() ? facing : outside;
                if (glass.isTwoWay() && glass.mirrorsFace(ledge == SillSide.INWARD ? coating.getOpposite() : coating, face, 0)) {
                    sprite = library.silver;
                    out.material(library.solid);
                    FurnitureMeshes.finishFace(out, true);
                    out.spriteBake(sprite, 0);
                } else {
                    if (opaque == null) out.emit();
                    else transparent.add(q.toBakedQuad(library.palette));
                    return;
                }
            } else sprite = library.brass;  // OIK1's second fixed material carries black lead.
            if (opaque == null) out.emit();
            else opaque.add(out, sprite);
        }
    }
}
