package com.oliver.oikos.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.oliver.oikos.client.SofaNormals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The AO-selected quad diagonal may rotate the four vertices before the push. */
@Pseudo
@Mixin(targets = "link.infra.indium.renderer.render.TerrainRenderContext", remap = false)
abstract class IndiumSofaNormalsMixin implements SofaNormals.Context {
    @Unique private SofaNormals oikos$sofa;

    @Override public SofaNormals oikos$sofaNormals() {
        if (oikos$sofa == null) oikos$sofa = new SofaNormals();
        return oikos$sofa;
    }

    @ModifyExpressionValue(method = "bufferQuad", require = 0, at = @At(value = "INVOKE",
            target = "Lme/jellysquid/mods/sodium/client/model/quad/properties/ModelQuadOrientation;getVertexIndex(I)I"))
    private int oikos$rememberNormal(int source, @Coerce Object quad, @Coerce Object material) {
        if (oikos$sofa != null) oikos$sofa.capture(quad, source);
        return source;
    }
}
