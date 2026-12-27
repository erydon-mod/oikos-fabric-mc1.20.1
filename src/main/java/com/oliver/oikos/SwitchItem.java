package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class SwitchItem extends BlockItem {
    public SwitchItem(SwitchBlock block, Settings settings) {
        super(block, settings.maxCount(1));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if (player instanceof ServerPlayerEntity server) {
            int slot = hand == Hand.OFF_HAND ? 40 : SwitchRack.handSlot(server);
            SwitchNetwork.open(server, slot, null);
        }
        return TypedActionResult.success(player.getStackInHand(hand), world.isClient);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        var player = context.getPlayer();
        var pos = context.getBlockPos();
        // Minecraft bypasses block use when sneaking with an item in hand.
        if (player != null && player.isSneaking() && context.getWorld().getBlockState(pos).getBlock() instanceof SwitchBlock) {
            if (player instanceof ServerPlayerEntity server) SwitchNetwork.open(server, SwitchNetwork.PLACED, pos);
            return ActionResult.success(context.getWorld().isClient);
        }
        var stack = context.getStack();
        if (stack.getCount() != 1 || stack.getSubNbt(BLOCK_STATE_TAG_KEY) != null) return ActionResult.FAIL;
        var data = SwitchData.read(stack);
        if (data != null) {
            var target = new net.minecraft.item.ItemPlacementContext(context).getBlockPos();
            if (!data.dimension().equals(context.getWorld().getRegistryKey().getValue())
                    || !SwitchNetwork.near(target, data.lights())) {
                if (context.getWorld().isClient && player != null)
                    player.sendMessage(Text.translatable("oikos.switch.mount_distance"), true);
                return ActionResult.FAIL;
            }
            return super.useOnBlock(context);
        }
        return player == null ? ActionResult.PASS : use(context.getWorld(), player, context.getHand()).getResult();
    }

    // Copy only the validated switch data. Ignore any attached generic BlockEntityTag.
    @Override
    protected boolean postPlacement(BlockPos pos, World world, @Nullable PlayerEntity player, ItemStack stack,
                                    BlockState state) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof SwitchBlockEntity plate) {
            plate.setData(SwitchData.read(stack));
            return true;
        }
        return false;
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> lines, TooltipContext context) {
        var data = SwitchData.read(stack);
        if (data == null) {
            lines.add(Text.translatable("oikos.switch.unpaired").formatted(Formatting.GRAY));
        } else {
            lines.add(getName().copy().formatted(Formatting.GRAY));
            lines.add(Text.translatable("oikos.switch.linked", data.lights().size()).formatted(Formatting.GOLD));
            lines.add(Text.translatable("oikos.switch.edit").formatted(Formatting.GRAY));
        }
    }
}
