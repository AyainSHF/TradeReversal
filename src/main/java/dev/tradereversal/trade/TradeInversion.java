package dev.tradereversal.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/**
 * Pure inversion of a final normal trade.
 *
 * <p>The result becomes the single reverse payment. Each original cost becomes an
 * ordered output batch. A cost larger than one allowed stack is split without losing
 * items or data components.</p>
 */
public final class TradeInversion {
    private TradeInversion() {
    }

    public static Optional<Reversal> reverse(ItemStack costA, ItemStack costB, ItemStack result) {
        if (result.isEmpty() || result.getCount() <= 0 || result.getCount() > result.getMaxStackSize()) {
            return Optional.empty();
        }

        List<ItemStack> outputs = new ArrayList<>();
        if (!addOutputBatches(outputs, costA) || !addOutputBatches(outputs, costB) || outputs.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new Reversal(result.copy(), List.copyOf(outputs)));
    }

    private static boolean addOutputBatches(List<ItemStack> outputs, ItemStack cost) {
        if (cost.isEmpty()) {
            return true;
        }

        int remaining = cost.getCount();
        int maxStack = cost.getMaxStackSize();
        if (remaining <= 0 || maxStack <= 0) {
            return false;
        }

        while (remaining > 0) {
            int count = Math.min(remaining, maxStack);
            outputs.add(cost.copyWithCount(count));
            remaining -= count;
        }
        return true;
    }

    /**
     * @param payment the exact stack required from the player in the reversed trade
     * @param outputs ordered outputs; the first is previewed, the rest are pending payouts
     */
    public record Reversal(ItemStack payment, List<ItemStack> outputs) {
        public Reversal {
            payment = payment.copy();
            outputs = outputs.stream().map(ItemStack::copy).toList();
        }
    }
}
