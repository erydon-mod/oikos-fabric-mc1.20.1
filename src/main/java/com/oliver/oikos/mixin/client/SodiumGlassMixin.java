package com.oliver.oikos.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.oikos.BathroomBlock;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.WineRackBlock;
import com.oliver.oikos.WindowBlock;
import com.oliver.oikos.client.SodiumTerrain;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderLayers.class)
abstract class SodiumGlassMixin {
    @ModifyReturnValue(method = "getBlockLayer", at = @At("RETURN"))
    private static RenderLayer oikos$glass(RenderLayer layer, BlockState state) {
        return (state.getBlock() instanceof CabinetBlock || state.getBlock() instanceof WineRackBlock
                || state.getBlock() instanceof WindowBlock || state.getBlock() instanceof BathroomBlock)
                && SodiumTerrain.glassPass()
                ? RenderLayer.getTranslucent() : layer;
    }
}
