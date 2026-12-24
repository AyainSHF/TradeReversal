package dev.tradereversal.trade;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Durable, player-owned outputs that have already been paid for. This record never
 * contains an unpaid preview; it only exists after the first output was taken.
 */
public record PendingPayout(List<ItemStack> stacks) {
    public static final PendingPayout EMPTY = new PendingPayout(List.of());
    public static final Codec<PendingPayout> CODEC =
            ItemStack.CODEC.listOf().xmap(PendingPayout::new, PendingPayout::stacks);

    public PendingPayout {
        stacks = stacks.stream().map(ItemStack::copy).toList();
    }

    public boolean isEmpty() {
        return this.stacks.isEmpty();
    }
}
