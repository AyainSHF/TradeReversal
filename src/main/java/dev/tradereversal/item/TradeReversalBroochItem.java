package dev.tradereversal.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A Curios body accessory. Its trade effect is implemented on the server; the item
 * itself only carries the description.
 */
public final class TradeReversalBroochItem extends Item {
    private static final String PREFIX = "tooltip.tradereversal.trade_reversal_brooch.";

    public TradeReversalBroochItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(PREFIX + "effect").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(PREFIX + "two_stage").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(PREFIX + "no_extra_payment").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(PREFIX + "remove").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(PREFIX + "nbt").withStyle(ChatFormatting.DARK_GRAY));
    }
}
