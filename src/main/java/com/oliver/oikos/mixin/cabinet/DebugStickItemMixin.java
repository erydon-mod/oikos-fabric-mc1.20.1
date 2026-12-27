package com.oliver.oikos.mixin.cabinet;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.DebugStickProperties;
import com.oliver.oikos.Oikos;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DebugStickItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.Collection;

/** Keep vanilla property selection, permissions, and forward/reverse cycling. */
@Mixin(DebugStickItem.class)
abstract class DebugStickItemMixin {
    private static final String USE = "use(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/block/BlockState;"
            + "Lnet/minecraft/world/WorldAccess;Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/item/ItemStack;)Z";

    // Filter the stored result so ERYDON can still redirect the state manager calls.
    @ModifyVariable(method = USE, at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private Collection<Property<?>> oikos$controls(Collection<Property<?>> properties, PlayerEntity player,
                                                   BlockState state, WorldAccess world, BlockPos pos) {
        return DebugStickProperties.visible(properties, state, world, pos);
    }

    // A stick remembers a property per block ID, even across different stack
    // positions. Re-select instead of applying an edit to an unrelated field.
    @ModifyVariable(method = USE, at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private Property<?> oikos$remembered(Property<?> selected, @Local(ordinal = 0) Collection<Property<?>> controls,
                                         @Local(argsOnly = true) BlockState state,
                                         @Local(argsOnly = true) LocalBooleanRef update) {
        if (selected != null && !controls.contains(selected)
                && Oikos.MOD_ID.equals(Registries.BLOCK.getId(state.getBlock()).getNamespace())) {
            update.set(false);
            return null;
        }
        return selected;
    }

    // Both the select and update messages include a property name and a value.
    // At this point the world contains the selected block's final state. Send
    // a nested translation so each player gets the name in their own language.
    @ModifyArgs(method = USE,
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
}
