package com.oliver.oikos.mixin.client;

import com.oliver.oikos.client.SofaNormals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.compat.sodium.impl.vertex_format.terrain_xhfp.XHFPTerrainVertex", remap = false)
abstract class IrisSofaNormalsMixin {
    // Iris 1.7.6 computes normalV once, then loads it once per vertex in write.
    // Restrict the change to that named load. Leave its UVs, tangents, light,
    // material and other mods' vertex changes alone.
    @ModifyVariable(method = "write", name = "normalV", at = @At("LOAD"), require = 0)
    private int oikos$fabricNormal(int face) {
        return SofaNormals.next(face);
    }
}
