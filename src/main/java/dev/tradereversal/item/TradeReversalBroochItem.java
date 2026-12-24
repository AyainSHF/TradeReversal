package dev.tradereversal.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A Curios body robe. Its trade effect is implemented on the server; the item
 * itself only carries the single-line description.
 */
public final class TradeReversalBroochItem extends Item {
    private static final String DESCRIPTION_KEY = "tooltip.tradereversal.trade_reversal_brooch.description";

    public TradeReversalBroochItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(DESCRIPTION_KEY).withStyle(ChatFormatting.GRAY));
    }
}
