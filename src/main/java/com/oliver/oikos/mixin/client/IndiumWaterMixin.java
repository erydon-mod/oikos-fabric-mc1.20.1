package com.oliver.oikos.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.oliver.oikos.client.BasinWater;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "link.infra.indium.renderer.render.AbstractBlockRenderContext", remap = false)
abstract class IndiumWaterMixin {
    @WrapOperation(method = "renderQuad", at = @At(value = "INVOKE",
            target = "Llink/infra/indium/renderer/render/AbstractBlockRenderContext;bufferQuad("
                    + "Llink/infra/indium/renderer/mesh/MutableQuadViewImpl;"
                    + "Lme/jellysquid/mods/sodium/client/render/chunk/terrain/material/Material;)V"))
    private void oikos$water(@Coerce Object buffer, @Coerce Object quad, @Coerce Object material,
                             Operation<Void> push) {
        if (((QuadView) quad).tag() == BasinWater.TAG) {
            BasinWater.push(() -> push.call(buffer, quad, material));
        } else {
            push.call(buffer, quad, material);
        }
    }
}
