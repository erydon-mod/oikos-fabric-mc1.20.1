package com.oliver.oikos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.oliver.oikos.PictureLightBlock;
import com.oliver.oikos.SwitchLights;
import com.oliver.oikos.SwitchSurvey;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One editor-local buffer of visible baked block models. No terrain pass or world camera changes.
 */
final class SwitchRoom implements AutoCloseable {
    private static final int MAX_QUADS = 125_000;
    private final MinecraftClient client = MinecraftClient.getInstance();
    private final ClientWorld world;
    private final SwitchSurvey.Room room;
    private final SodiumTerrain.Scratch scratch = new SodiumTerrain.Scratch();
    private final Random random = Random.create();
    private final Matrix4f projection = new Matrix4f();
    private final List<Vector3f> bounds = new ArrayList<>();
    private final List<BlockPos> sources;
    private final Set<BlockPos> available = new HashSet<>();
    private final Set<BlockPos> illuminated = new HashSet<>();
    private VertexBuffer mesh;
    private int lastRadius = -1, lastSides, count;
    private Object atlas;
    private final BlockPos origin;

    SwitchRoom(ClientWorld world, BlockPos origin, List<BlockPos> sources) {
        this.world = world;
        this.origin = origin;
        this.room = SwitchSurvey.room(world, origin);
        this.sources = sources;
        refresh();
    }

    boolean available(BlockPos body) {
        return available.contains(body);
    }

    boolean lit(BlockPos body) {
        return illuminated.contains(body);
    }

    // State changes can come from testing, another switch, or another player.
    void refresh() {
        for (var pos : sources) {
            var state = SwitchLights.power(world, pos);
            boolean changed =
                    state == SwitchLights.Power.MISSING
                            ? available.remove(pos)
                            : available.add(pos);
            if ((state == SwitchLights.Power.ON ? illuminated.add(pos) : illuminated.remove(pos))
                    || changed) {
                lastRadius = -1;
            }
        }
    }

    static Vec3d centre(ClientWorld world, BlockPos body) {
        if (world.isChunkLoaded(body)) {
            var state = world.getBlockState(body);
            if (state.getBlock() instanceof PictureLightBlock)
                return PictureLightBlock.source(world, body, state);
            var outline = state.getOutlineShape(world, body);
            if (!outline.isEmpty()) return outline.getBoundingBox().getCenter().add(Vec3d.of(body));
        }
        return Vec3d.ofCenter(body);
    }

    Vector3f project(Vec3d point) {
        return projection.transformPosition(
                new Vector3f(
                        (float) (point.x - origin.getX()),
                        (float) (point.y - origin.getY()),
                        (float) (point.z - origin.getZ())));
    }

    private boolean cut(BlockPos pos, BlockState state, int sides) {
        if (pos.getY() <= room.floor() || SwitchLights.candidate(state)) return false;
        int dx = pos.getX() - origin.getX(), dz = pos.getZ() - origin.getZ();
        if (dx == 0 && dz == 0) return false;
        boolean edge =
                Math.abs(dx) > Math.abs(dz)
                        ? (sides & (dx > 0 ? 1 : 2)) != 0
                        : (sides & (dz > 0 ? 4 : 8)) != 0;
        if (!edge) return false;
        // Only remove the near wall. A low table or desk remains visible.
        if (pos.getY() <= origin.getY() + 1) {
            var above = pos.withY(origin.getY() + 2);
            if (world.getBlockState(above).getCollisionShape(world, above).isEmpty()) return false;
        }
        return !state.getCollisionShape(world, pos).isEmpty();
    }

    private void bake(int radius, int sides) {
        lastSides = sides;
        lastRadius = radius;
        count = 0;
        bounds.clear();
        var points = new ArrayList<Vec3d>();
        for (var pos : illuminated) {
            if (!(world.getBlockState(pos).getBlock() instanceof com.oliver.oikos.BlindBlock))
                points.add(centre(world, pos));
        }
        var buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        try {
            for (var pos : room.blocks()) {
                int x = pos.getX() - origin.getX(),
                        y = pos.getY() - origin.getY(),
                        z = pos.getZ() - origin.getZ();
                if (Math.abs(x) > radius || Math.abs(z) > radius || !world.isChunkLoaded(pos))
                    continue;
                var state = world.getBlockState(pos);
                if (state.getRenderType() != BlockRenderType.MODEL || cut(pos, state, sides))
                    continue;
                var model = client.getBlockRenderManager().getModel(state);
                bounds.add(new Vector3f(x, y, z));
                double warmth = 0;
                for (var point : points)
                    warmth +=
                            .44
                                    / (1
                                            + point.squaredDistanceTo(
                                                    x + origin.getX() + .5,
                                                    y + origin.getY() + .5,
                                                    z + origin.getZ() + .5));
                float light = (float) Math.min(1.15, .64 + warmth);
                if (SwitchLights.candidate(state)) light = lit(pos) ? 1.22f : .66f;
                float brightness = light;
                if (count >= MAX_QUADS) break;
                if (SodiumTerrain.furniture(model)) {
                    // The same material projection, neighbours and layer offsets as the terrain
                    // mesh.
                    var terrain = new SodiumTerrain(world, pos, scratch);
                    terrain.preview(
                            () -> {
                                append(
                                        buf,
                                        model.getQuads(state, null, random),
                                        pos,
                                        state,
                                        brightness);
                                // Polished boards (including the floor) bucket their exterior faces
                                // by direction.
                                if (model instanceof PolishedModel)
                                    for (var d : Direction.values()) {
                                        if (d != Direction.DOWN)
                                            append(
                                                    buf,
                                                    model.getQuads(state, d, random),
                                                    pos,
                                                    state,
                                                    brightness);
                                    }
                                if (!terrain.glass.isEmpty())
                                    append(buf, terrain.glass, pos, state, brightness);
                            });
                } else {
                    long seed = state.getRenderingSeed(pos);
                    random.setSeed(seed);
                    append(buf, model.getQuads(state, null, random), pos, state, light);
                    for (var d : Direction.values()) {
                        if (d == Direction.DOWN) continue;
                        random.setSeed(seed);
                        append(buf, model.getQuads(state, d, random), pos, state, light);
                    }
                }
            }
        } finally {
            var built = buf.endNullable();
            if (built != null) {
                if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
                mesh.bind();
                try {
                    mesh.upload(built);
                } finally {
                    VertexBuffer.unbind();
                }
            }
        }
    }

    private void append(
            BufferBuilder buf, List<BakedQuad> quads, BlockPos pos, BlockState state, float light) {
        int x = pos.getX() - origin.getX(),
                y = pos.getY() - origin.getY(),
                z = pos.getZ() - origin.getZ();
        for (var q : quads) {
            if (count == MAX_QUADS) return;
            int[] a = q.getVertexData();
            int step = a.length / 4;
            if (step < 6) continue;
            float shade =
                    light
                            * switch (q.getFace().getAxis()) {
                                case X -> .81f;
                                case Z -> .95f;
                                case Y -> q.getFace() == Direction.DOWN ? .58f : 1f;
                            };
            int color =
                    q.hasColor()
                            ? client.getBlockColors().getColor(state, world, pos, q.getColorIndex())
                            : -1;
            int r = Math.min(255, (int) ((color >> 16 & 255) * shade));
            int g = Math.min(255, (int) ((color >> 8 & 255) * shade * .97f));
            int b = Math.min(255, (int) ((color & 255) * shade * .91f));
            for (int i = 0; i < 4; i++) {
                int j = i * step;
                buf.vertex(
                                x + Float.intBitsToFloat(a[j]),
                                y + Float.intBitsToFloat(a[j + 1]),
                                z + Float.intBitsToFloat(a[j + 2]))
                        .texture(Float.intBitsToFloat(a[j + 4]), Float.intBitsToFloat(a[j + 5]))
                        .color(r, g, b, 255)
                        .next();
            }
            count++;
        }
    }

    void draw(
            DrawContext ctx,
            int left,
            int top,
            int width,
            int height,
            float angle,
            boolean plan,
            int radius) {
        float yaw = plan ? 0 : (float) Math.toRadians(angle);
        float pitch = (float) Math.toRadians(plan ? 90 : 30);
        int sides = plan ? 0 : (Math.sin(yaw) > 0 ? 1 : 2) | (Math.cos(yaw) > 0 ? 4 : 8);
        ctx.draw();
        var current = client.getBakedModelManager().getMissingModel();
        if (atlas != current || lastRadius != radius || sides != lastSides) {
            atlas = current;
            bake(radius, sides);
        }
        var camera = new Matrix4f().rotateX(pitch).rotateY(-yaw);
        var low = new Vector3f(Float.POSITIVE_INFINITY);
        var high = new Vector3f(Float.NEGATIVE_INFINITY);
        var v = new Vector3f();
        for (var p : bounds) {
            camera.transformPosition(v.set(p).add(.5f, .5f, .5f));
            low.min(v);
            high.max(v);
        }
        if (bounds.isEmpty()) {
            low.set(-1, -1, -1);
            high.set(1, 1, 1);
        }
        float scale =
                Math.min(
                        (width - 8) / (high.x - low.x + 1.6f),
                        (height - 6) / (high.y - low.y + 1.9f));
        projection
                .identity()
                .translate(left + width * .5f, top + height * .5f, 100)
                .scale(scale, -scale, 2)
                .translate(-(low.x + high.x) * .5f, -(low.y + high.y) * .5f, 0)
                .mul(camera);
        if (mesh == null || count == 0) return;
        ctx.enableScissor(left, top, left + width, top + height);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        mesh.bind();
        try {
            var model =
                    new Matrix4f(RenderSystem.getModelViewMatrix())
                            .mul(ctx.getMatrices().peek().getPositionMatrix())
                            .mul(projection);
            mesh.draw(model, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        } finally {
            VertexBuffer.unbind();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            ctx.disableScissor();
        }
    }

    @Override
    public void close() {
        if (mesh != null) mesh.close();
        mesh = null;
    }
}
