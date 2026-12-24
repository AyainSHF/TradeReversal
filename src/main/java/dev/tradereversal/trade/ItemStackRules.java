package dev.tradereversal.trade;

import net.minecraft.world.item.ItemStack;

/**
 * Full-stack comparisons. Count is kept separate because the trade's payment may
 * contain extra copies beyond the amount consumed by one transaction.
 */
public final class ItemStackRules {
    private ItemStackRules() {
    }

    public static boolean sameStack(ItemStack first, ItemStack second) {
        return !first.isEmpty() && !second.isEmpty()
                && first.getCount() == second.getCount()
                && ItemStack.isSameItemSameComponents(first, second);
    }

    public static boolean containsPayment(ItemStack offered, ItemStack required) {
        return !offered.isEmpty() && !required.isEmpty()
                && offered.getCount() >= required.getCount()
                && ItemStack.isSameItemSameComponents(offered, required);
    }
}
