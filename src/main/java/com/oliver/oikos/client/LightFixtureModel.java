package com.oliver.oikos.client;

import com.oliver.oikos.LightFixture;
import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.PictureLightBlock;
import com.oliver.oikos.SwitchBlock;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/** Static meshes shared across switch states, extension lengths and panel depths. */
final class LightFixtureModel extends ForwardingBakedModel {
    static final class Library {
        // OIK1 order in tools/lights/fixtures.cjs.
        private static final String[] NAMES = {"dark", "bronze", "antique", "black", "iron", "wax", "wick", "brass",
                "glass", "bulb", "selenephos", "glass_lit", "bulb_lit", "selenephos_lit", "flame", "heart",
                "porcelain", "oyster", "binding", "porcelain_lit", "oyster_lit", "binding_lit"};
        private final FurnitureMeshes.Finish[] finishes = new FurnitureMeshes.Finish[NAMES.length];
        private final FurnitureMeshes shapes;
        private final Map<Mesh, List<BakedQuad>> vanilla = new ConcurrentHashMap<>();

        Library(Renderer renderer, Function<String, Sprite> textures) {
            var solid = renderer.materialFinder().blendMode(BlendMode.SOLID).find();
            var glow = renderer.materialFinder().blendMode(BlendMode.SOLID).emissive(true)
                    .disableDiffuse(true).ambientOcclusion(TriState.FALSE).find();
            for (int i = 0; i < NAMES.length; i++) {
                String name = NAMES[i];
                Sprite sprite = textures.apply(name);
                var surface = name.endsWith("_lit") || name.equals("flame") || name.equals("heart") ? glow : solid;
                if (name.equals("wax")) {
                    PictureLightShader.wax(sprite);
                    surface = renderer.materialFinder().blendMode(BlendMode.SOLID).disableDiffuse(true).find();
                }
                finishes[i] = new FurnitureMeshes.Finish(sprite, surface);
            }
            shapes = new FurnitureMeshes(renderer, "/assets/oikos/fixtures/meshes.bin.gz", null, null, finishes);
        }

        private Sprite sprite(int tag) {
            return finishes[tag - FurnitureMeshes.BRASS - 1].sprite();
        }

        private List<BakedQuad> bake(Mesh shape) {
            return vanilla.computeIfAbsent(shape, mesh -> {
                var quads = new ArrayList<BakedQuad>();
                mesh.forEach(q -> quads.add(q.toBakedQuad(sprite(q.tag()))));
                return List.copyOf(quads);
            });
        }
    }

    private final Library library;
    private final Direction front;
    private final Mesh[] shapes, raised;
    private final Mesh spigot;
    private final boolean desk;
    private final Mesh icon;
    private volatile List<BakedQuad> baked, bakedRaised;

    // The mounting plate stays put during the short mechanical click.
    LightFixtureModel(BakedModel fallback, Library library, String id, Direction front, String variant) {
        wrapped = fallback;
        this.library = library;
        desk = false;
        raised = null;
        boolean item = variant.equals("inventory");
        this.front = front;
        Function<String, Mesh> part = key -> library.shapes.group(id + key)[front.getHorizontal()];
        spigot = null;
        icon = item ? part.apply("/icon") : null;
        shapes = item ? new Mesh[]{icon}
                : new Mesh[]{part.apply(""), part.apply(variant.contains("powered=true") ? "/pressed" : "/idle")};
    }

    LightFixtureModel(BakedModel fallback, Library library, LightFixture fixture, Direction front, String variant) {
        boolean item = variant.equals("inventory");
        wrapped = fallback;
        this.library = library;
        this.front = front;
        Function<String, Mesh> part = key -> library.shapes.group(fixture.id + key)[front.getHorizontal()];
        Mesh[] recessed = null;
        // Only the lowest block contains a light source. Moving the shade
        // down reuses the original body and replaces the canopy with a hub.
        if (item) {
            shapes = new Mesh[]{part.apply("/icon")};
        } else if (fixture.pendant() && variant.contains("part=top")) {
            shapes = new Mesh[]{part.apply("/canopy"), part.apply("/top")};
            recessed = new Mesh[]{part.apply("/raised_canopy"), part.apply("/raised_top")};
        } else if (fixture.pendant() && variant.contains("part=rod")) {
            shapes = new Mesh[]{part.apply("/rod")};
        } else {
            String profile = variant.contains("size=large") ? "/large" : variant.contains("shade=round") ? "/round" : "";
            String lit = variant.contains("lit=true") ? "/on" : "/off";
            Mesh body = part.apply(profile), shade = part.apply(profile + lit);
            if (fixture.pendant()) {
                boolean bottom = variant.contains("part=bottom");
                shapes = new Mesh[]{part.apply(bottom ? "/bottom" : "/canopy"), part.apply(profile + "/stays"), body, shade};
                if (!bottom) recessed = new Mesh[]{part.apply("/raised_canopy"), part.apply(profile + "/raised_stays"), body, shade};
            } else {
                shapes = new Mesh[]{body, shade};
                if (fixture.mount == LightFixture.Mount.CEILING) {
                    recessed = new Mesh[]{part.apply("/raised"), part.apply("/raised" + lit)};
                }
            }
        }
        raised = recessed;
        desk = !item && fixture.mount == LightFixture.Mount.DESK;
        spigot = !item && fixture.mount == LightFixture.Mount.WALL ? part.apply("/spigot") : null;
        icon = item ? shapes[0] : null;
    }

    @Override
    public boolean isVanillaAdapter() {
        return icon != null;
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        for (Mesh shape : shapes) shape.outputTo(context.getEmitter());
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos,
                               Supplier<Random> random, RenderContext context) {
        QuadEmitter out = context.getEmitter();
        int layers = mountLayers(world, state, pos);
        if (layers != 0) onLayers(world, state, pos, layers, out, null);
        else {
            var parts = raised != null && PictureLightBlock.recessed(world, pos) ? raised : shapes;
            for (Mesh shape : parts) shape.outputTo(out);
        }
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        if (side != null) return List.of();
        if (icon != null) return library.bake(icon);
        var terrain = SodiumTerrain.current();
        int layers = terrain == null ? 0 : mountLayers(terrain.world, state, terrain.pos);
        if (layers != 0) {
            var result = new SodiumTerrain.Quads(terrain, 2200);
            onLayers(terrain.world, state, terrain.pos, layers, result.editor(library.shapes.renderer), result);
            return result;
        }
        boolean lift = raised != null && terrain != null && PictureLightBlock.recessed(terrain.world, terrain.pos);
        var cached = lift ? bakedRaised : baked;
        if (cached == null) {
            var quads = new ArrayList<BakedQuad>();
            for (Mesh shape : lift ? raised : shapes) quads.addAll(library.bake(shape));
            cached = List.copyOf(quads);
            if (lift) bakedRaised = cached;
            else baked = cached;
        }
        return cached;
    }

    private int mountLayers(BlockRenderView world, BlockState state, BlockPos pos) {
        if (world == null || state == null) return 0;
        if (desk) return PictureLightBlock.deskDrop64(world, pos);
        if (spigot == null && !(state.getBlock() instanceof SwitchBlock)) return 0;
        var wall = world.getBlockState(pos.offset(front.getOpposite()));
        if (wall.getBlock() instanceof PanellingBlock) return wall.get(PanellingBlock.LAYERS);
        // A projected light still needs the transform but has no panel spigot.
        return spigot != null && (state.get(PictureLightBlock.OFFSET) != 0
                || PictureLightBlock.extension(state) != 0) ? -1 : 0;
    }

    private void onLayers(BlockRenderView world, BlockState state, BlockPos pos, int layers, QuadEmitter out,
                         SodiumTerrain.Quads result) {
        if (desk) {
            for (Mesh shape : shapes) draw(shape, layers / 64f, 0, 0, out, result);
            return;
        }
        float inset = (float) PictureLightBlock.inset(world, pos, state);
        if (spigot != null && layers > 0) {
            float depth = PanellingMeshes.woodRecess(8.2f, layers) + .03f / 64;
            draw(spigot, inset, depth, 0, out, result);
        }
        float extension = (float) PictureLightBlock.extension(state);
        for (Mesh shape : shapes) draw(shape, inset, 0, extension, out, result);
    }

    private void draw(Mesh shape, float inset, float depth, float extension, QuadEmitter out, SodiumTerrain.Quads result) {
        int dx = desk ? 0 : front.getOffsetX(), dz = desk ? 0 : front.getOffsetZ();
        float drop = desk ? inset : 0;
        shape.forEach(q -> {
            out.copyFrom(q);
            for (int i = 0; i < 4; i++) {
                float shift = inset;
                if (extension != 0 && .5f + (q.x(i)-.5f)*dx + (q.z(i)-.5f)*dz > 9f/64) shift -= extension;
                // Stretch just the rear edge of the spigot, preserving the
                // face of the plate and the proportions of its cast detail.
                if (depth > 0 && .5f + (q.x(i)-.5f)*dx + (q.z(i)-.5f)*dz < 0) shift += depth - 1f/64;
                out.pos(i, q.x(i) - dx*shift, q.y(i) - drop, q.z(i) - dz*shift);
            }
            if (result == null) out.emit();
            else result.add(out, library.sprite(q.tag()));
        });
    }
}
