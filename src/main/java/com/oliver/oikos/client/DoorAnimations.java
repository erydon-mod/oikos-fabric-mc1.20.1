package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfDoorBlock;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.HingeMotion;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.concurrent.ConcurrentHashMap;

import static com.oliver.oikos.BookshelfDoorBlock.*;

/**
 * Cabinets and hidden bookshelves share a single transient draw list.
 * Chunk workers read the target and frame only. Meshes, animation and cleanup
 * are owned by the client thread. No block entities or extra door packets.
 */
public final class DoorAnimations {
    private static final int RANGE = 64;
    private static final ConcurrentHashMap<BlockPos, Motion> MOVING = new ConcurrentHashMap<>();
    private static ClientWorld owner;

    private DoorAnimations() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(DoorAnimations::finish);
        WorldRenderEvents.AFTER_ENTITIES.register(DoorAnimations::draw);
    }

    static OpenDoorModel moving(BlockPos pos, BlockState state) {
        return movingModel(pos, state) instanceof OpenDoorModel door ? door : null;
    }

    static BakedModel movingModel(BlockPos pos, BlockState state) {
        if (MOVING.isEmpty()) return null;
        Motion motion = MOVING.get(pos);
        return motion != null && motion.target == state ? motion.model : null;
    }

    private static final class Motion {
        final BlockState target, modelState;
        final BakedModel model;
        final HingeMotion swing;
        final Box bounds;
        int mask = -1;
        Mesh leaf;

        Motion(BlockPos pos, BlockState target, BlockState modelState, BakedModel model, HingeMotion swing) {
            this.target = target;
            this.modelState = modelState;
            this.model = model;
            this.swing = swing;
            bounds = new Box(pos).expand(1, 0, 1);
        }

        // Neighbouring updates can arrive later in the same packet. Select
        // the hinge at draw time, not halfway through a connected panel edit.
        Mesh leaf(OpenDoorModel door, Renderer renderer, BlockPos pos, int currentMask) {
            if (mask != currentMask) {
                mask = currentMask;
                leaf = door.movingLeaf(renderer, modelState, pos, mask);
            }
            return leaf;
        }
    }

    public static void changed(ClientWorld world, BlockPos pos, BlockState before, BlockState after) {
        if (before == after) return;
        if (owner != null && owner != world) {
            MOVING.clear();
            owner = null;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        boolean cabinet = before.getBlock() instanceof CabinetBlock;
        Motion next = null;
        if (world == client.world && pos.isWithinDistance(client.gameRenderer.getCamera().getPos(), RANGE)) {
            next = motion(client, pos, before, after, cabinet);
        }
        if (next == null) {
            MOVING.remove(pos);
        } else {
            owner = world;
            MOVING.put(pos.toImmutable(), next);
        }
        // Prioritise the handoff near the player. Otherwise a queued chunk
        // upload can show both poses in the same frame.
        if (next != null && pos.isWithinDistance(client.gameRenderer.getCamera().getPos(), 16)) {
            HingeMotion.requestRedraw(pos);
            world.updateListeners(pos, before, after, Block.REDRAW_ON_MAIN_THREAD);
        } else if (cabinet && after.isOf(before.getBlock())) {
            // Only facing selects the JSON model. Vanilla may otherwise skip
            // display, inlay, stack and distant open/closed changes.
            world.updateListeners(pos, before, after, Block.NOTIFY_LISTENERS);
        }
    }

    private static Motion motion(MinecraftClient client, BlockPos pos, BlockState before, BlockState after,
                                 boolean cabinet) {
        if (RendererAccess.INSTANCE.getRenderer() == null && !SodiumTerrain.supported()) return null;
        Motion last = MOVING.get(pos);
        HingeMotion previous = last != null && last.target == before ? last.swing : null;
        if (cabinet) {
            var swing = CabinetRenderer.transition(before, after, previous, HingeMotion.now());
            if (swing == null) return null;
            var model = client.getBlockRenderManager().getModel(after);
            return model instanceof CabinetModel ? new Motion(pos, after, after, model, swing) : null;
        }

        if (!samePanel(before, after) || before.get(OPEN).equals(after.get(OPEN))
                || (before.get(FACING) != after.get(FACING) && openingSide(before) != after.get(FACING))) {
            return null;
        }
        // Hidden leaves are baked with their open frame, including during closing.
        BlockState modelState = after.get(OPEN) ? after : before;
        var model = client.getBlockRenderManager().getModel(modelState);
        if (!(model instanceof OpenDoorModel door) || door.isVanillaAdapter()) return null;
        return new Motion(pos, after, modelState, model, HingeMotion.begin(HingeMotion.now(), after.get(OPEN), previous));
    }

    private static void finish(MinecraftClient client) {
        if (owner == null) return;
        if (owner != client.world) {
            MOVING.clear();
        } else {
            var world = owner;
            long tick = HingeMotion.now();
            MOVING.forEach((pos, motion) -> {
                if (!world.isChunkLoaded(pos) || world.getBlockState(pos) != motion.target) {
                    MOVING.remove(pos);
                } else if (motion.swing.done(tick)
                        || client.getBlockRenderManager().getModel(motion.modelState) != motion.model) {
                    MOVING.remove(pos);
                    if (pos.isWithinDistance(client.gameRenderer.getCamera().getPos(), 16)) {
                        HingeMotion.requestRedraw(pos);
                        world.updateListeners(pos, motion.target, motion.target, Block.REDRAW_ON_MAIN_THREAD);
                    } else {
                        // At a distance, queue just this section at normal priority.
                        client.worldRenderer.scheduleBlockRender(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
                    }
                }
            });
        }
        if (MOVING.isEmpty()) owner = null;
    }

    private static void draw(WorldRenderContext context) {
        HingeMotion.finishRedraws();
        if (owner == null || owner != context.world() || context.consumers() == null) return;
        Renderer renderer = OikosClient.meshRenderer();
        var world = context.world();
        var camera = context.camera().getPos();
        var matrices = context.matrixStack();
        MOVING.forEach((pos, motion) -> {
            if (!world.isChunkLoaded(pos) || world.getBlockState(pos) != motion.target
                    || context.frustum() != null && !context.frustum().isVisible(motion.bounds)) return;
            var outside = pos.offset(motion.model instanceof CabinetModel cabinet
                    ? cabinet.front : openingSide(motion.modelState));
            int light = WorldRenderer.getLightmapCoordinates(world, world.isChunkLoaded(outside) ? outside : pos);
            matrices.push();
            matrices.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            float progress = motion.swing.progress(HingeMotion.now(), context.tickDelta());
            if (motion.model instanceof CabinetModel cabinet) {
                CabinetRenderer.draw(cabinet, pos, motion.target, progress, matrices, context.consumers(), light);
            } else {
                drawBookcase(context, renderer, pos, motion, progress, light);
            }
            matrices.pop();
        });
    }

    private static void drawBookcase(WorldRenderContext context, Renderer renderer, BlockPos pos, Motion motion,
                                     float progress, int light) {
        int mask = BookshelfDoorBlock.frameMask(motion.target, context.world(), pos);
        if ((mask & (LEFT | RIGHT)) == 0) return;
        // A reversed legacy cell realigns on closing. Its moving mesh still
        // uses the original open state, so keep the same physical hinge.
        if (motion.target.get(FACING) != motion.modelState.get(FACING)) mask = reversed(mask);
        Mesh leaf = motion.leaf((OpenDoorModel) motion.model, renderer, pos, mask);
        var vertices = context.consumers().getBuffer(RenderLayer.getEntitySolid(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE));
        var matrices = context.matrixStack();
        DoorLeaves.pose(matrices, motion.modelState, mask, progress);
        var entry = matrices.peek();
        leaf.forEach(q -> {
            for (int i = 0; i < 4; i++) {
                vertices.vertex(entry.getPositionMatrix(), q.x(i), q.y(i), q.z(i))
                        .color(255, 255, 255, 255).texture(q.u(i), q.v(i))
                        .overlay(OverlayTexture.DEFAULT_UV).light(light)
                        .normal(entry.getNormalMatrix(), q.normalX(i), q.normalY(i), q.normalZ(i)).next();
            }
        });
    }
}
