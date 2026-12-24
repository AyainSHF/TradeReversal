package dev.tradereversal.trade;

import dev.tradereversal.registry.ModRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Reads and writes the player's single pending payout using NeoForge's data
 * attachment. The attachment is registered by {@link ModRegistries}.
 */
public final class PendingPayouts {
    private PendingPayouts() {
    }

    public static PendingPayout get(ServerPlayer player) {
        return player.getData(ModRegistries.PENDING_PAYOUT.get());
    }

    public static void set(ServerPlayer player, List<ItemStack> stacks) {
        PendingPayout payout = new PendingPayout(stacks);
        if (payout.isEmpty()) {
            clear(player);
        } else {
            player.setData(ModRegistries.PENDING_PAYOUT.get(), payout);
        }
    }

    public static List<ItemStack> copyStacks(ServerPlayer player) {
        return new ArrayList<>(get(player).stacks());
    }

    public static void clear(ServerPlayer player) {
        player.removeData(ModRegistries.PENDING_PAYOUT.get());
    }

    /**
     * Delivers all paid-for outputs and removes the record. Inventory overflow drops at
     * the player's position, matching {@link net.minecraft.world.entity.player.Inventory}.
     */
    public static void deliverAll(ServerPlayer player) {
        PendingPayout payout = get(player);
        if (payout.isEmpty()) {
            return;
        }

        for (ItemStack stack : payout.stacks()) {
            player.getInventory().placeItemBackInInventory(stack.copy());
        }
        clear(player);
    }
}
