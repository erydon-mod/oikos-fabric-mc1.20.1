package com.oliver.oikos.mixin.client;

import com.oliver.oikos.BookshelfDoorBlock;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.client.DoorAnimations;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
abstract class ClientWorldDoorMixin {
    // Called on the client thread after the state is installed, before either
    // vanilla or Sodium schedules the changed section for rebuilding.
    @Inject(method = "scheduleBlockRerenderIfNeeded", at = @At("HEAD"))
    private void oikos$doorChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        if (before.getBlock() instanceof BookshelfDoorBlock || before.getBlock() instanceof CabinetBlock) {
            DoorAnimations.changed((ClientWorld) (Object) this, pos, before, after);
        }
    }
}
