package com.oliver.oikos.mixin.client;

import com.oliver.oikos.client.SodiumTerrain;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext", remap = false)
abstract class SodiumCabinetMixin implements SodiumTerrain.Context {
    @Shadow public abstract BlockPos pos();
    @Shadow public abstract BakedModel model();
    @Unique private BlockRenderView oikos$view;
    @Unique private SodiumTerrain.Scratch oikos$scratch;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void oikos$view(@Coerce Object slice, CallbackInfo ci) {
        if (slice instanceof BlockRenderView view && RendererAccess.INSTANCE.getRenderer() == null) {
            oikos$view = view;
        }
    }

    @Override
    public SodiumTerrain oikos$terrain() {
        if (oikos$view == null || !SodiumTerrain.furniture(model())) return null;
        if (oikos$scratch == null) oikos$scratch = new SodiumTerrain.Scratch();
        return new SodiumTerrain(oikos$view, pos(), oikos$scratch);
    }
}
