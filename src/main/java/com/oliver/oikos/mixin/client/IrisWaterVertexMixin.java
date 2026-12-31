package com.oliver.oikos.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.oliver.oikos.client.BasinWater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.compat.sodium.impl.vertex_format.terrain_xhfp.XHFPTerrainVertex", remap = false)
abstract class IrisWaterVertexMixin {
    @Unique private short oikos$water;

    @Inject(method = "write", at = @At("HEAD"))
    private void oikos$quad(CallbackInfoReturnable<Long> cir) {
        oikos$water = BasinWater.materialForQuad();
    }

    @ModifyExpressionValue(method = "write", at = @At(value = "FIELD",
            target = "Lnet/irisshaders/iris/compat/sodium/impl/block_context/BlockContextHolder;blockId:S"))
    private short oikos$blockId(short original) {
        return oikos$water == -1 ? original : oikos$water;
    }

    @ModifyExpressionValue(method = "write", at = @At(value = "FIELD",
            target = "Lnet/irisshaders/iris/compat/sodium/impl/block_context/BlockContextHolder;renderType:S"))
    private short oikos$fluid(short original) {
        return oikos$water == -1 ? original : (short) 1;
    }
}
