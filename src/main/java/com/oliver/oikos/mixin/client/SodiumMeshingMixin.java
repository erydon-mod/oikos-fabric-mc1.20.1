package com.oliver.oikos.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.oikos.client.SodiumTerrain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false)
abstract class SodiumMeshingMixin {
    @WrapOperation(method = "execute", require = 0, at = @At(value = "INVOKE",
            target = "Lme/jellysquid/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;renderModel("
                    + "Lme/jellysquid/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderContext;"
                    + "Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;)V"))
    private void oikos$renderFurniture(@Coerce Object renderer, @Coerce Object context, @Coerce Object buffers,
                                       Operation<Void> original) {
        var terrain = context instanceof SodiumTerrain.Context ctx ? ctx.oikos$terrain() : null;
        if (terrain == null) {
            original.call(renderer, context, buffers);
        } else {
            terrain.render(() -> original.call(renderer, context, buffers));
        }
    }
}
