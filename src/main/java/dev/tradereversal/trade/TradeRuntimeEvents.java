package dev.tradereversal.trade;

import dev.tradereversal.curios.CuriosWear;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server-side lifecycle glue: recover paid but unclaimed output and invalidate open
 * merchant screens when the brooch is equipped or removed.
 */
public final class TradeRuntimeEvents {
    private TradeRuntimeEvents() {
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!player.isAlive()) {
                // Pending payout is copied on death and delivered after respawn.
                continue;
            }

            PendingPayout pending = PendingPayouts.get(player);
            if (!pending.isEmpty() && !(player.containerMenu instanceof ServerReversalMenu)) {
                PendingPayouts.deliverAll(player);
            }

            if (player.containerMenu instanceof ServerReversalMenu menu) {
                menu.validateOpenMenu(CuriosWear.isWearingBrooch(player));
            } else if (player.containerMenu instanceof MerchantMenu
                    && CuriosWear.isWearingBrooch(player)) {
                // A vanilla menu was opened without the brooch and the player equipped it
                // while the screen was open. Close it; reopening now uses the reversal view.
                player.closeContainer();
            }
        }
    }
}
