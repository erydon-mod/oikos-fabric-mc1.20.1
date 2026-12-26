package com.oliver.oikos.mixin.cabinet;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.oikos.CabinetBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DebugStickItem;
import net.minecraft.item.ItemStack;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Keep vanilla property selection, permissions, and forward/reverse cycling. */
@Mixin(DebugStickItem.class)
abstract class DebugStickItemMixin {
    // Both the select and update messages include a property name and a value.
    // At this point the world contains the selected block's final state. Send
    // a nested translation so each player gets the name in their own language.
    @ModifyArgs(method = "use(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/block/BlockState;"
            + "Lnet/minecraft/world/WorldAccess;Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;translatable("
                    + "Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/text/MutableText;"))
    private void oikos$displayName(Args args, PlayerEntity player, BlockState original, WorldAccess world,
                                   BlockPos pos, boolean update, ItemStack stack) {
        if (!(original.getBlock() instanceof CabinetBlock)) return;
        Object[] values = args.get(1);
        if (values.length != 2 || !CabinetBlock.DISPLAY.getName().equals(values[0])) return;
        var current = world.getBlockState(pos);
        if (current.isOf(original.getBlock())) {
            values[1] = Text.translatable("oikos.display." + CabinetBlock.displayId(current));
        }
    }

    // A manual change to 'part' bypasses normal placement and neighbour updates.
    @ModifyReturnValue(method = "cycle(Lnet/minecraft/block/BlockState;Lnet/minecraft/state/property/Property;"
            + "Z)Lnet/minecraft/block/BlockState;", at = @At("RETURN"))
    private static BlockState oikos$keepDisplay(BlockState result, BlockState original, Property<?> property) {
        return property == CabinetBlock.PART && original.getBlock() instanceof CabinetBlock
                ? CabinetBlock.withPart(original, result.get(CabinetBlock.PART)) : result;
    }
}
