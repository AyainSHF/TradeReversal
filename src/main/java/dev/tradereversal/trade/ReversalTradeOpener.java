package dev.tradereversal.trade;

import dev.tradereversal.TradeReversalMod;
import dev.tradereversal.curios.CuriosWear;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.trading.Merchant;

/**
 * Opens the per-player server menu while leaving the client on the vanilla merchant
 * screen. Any merchant that uses {@link Merchant#openTradingScreen} is supported.
 */
public final class ReversalTradeOpener {
    private ReversalTradeOpener() {
    }

    /**
     * @return true when a reversal menu was opened and the caller must cancel vanilla
     * opening; false lets the vanilla method proceed unchanged.
     */
    public static boolean tryOpen(ServerPlayer player, Merchant merchant, Component title, int level) {
        if (!CuriosWear.isWearingBrooch(player)) {
            return false;
        }
        if (!PendingPayouts.get(player).isEmpty()) {
            PendingPayouts.deliverAll(player);
        }
        if (!ServerReversalMenu.canHandleAllOffers(merchant)) {
            TradeReversalMod.LOGGER.warn(
                    "Merchant {} has an offer that cannot be reversed strictly; opening the normal menu for {}",
                    merchant.getClass().getName(), player.getGameProfile().getName());
            return false;
        }

        OptionalInt containerId = player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new ServerReversalMenu(id, inventory, player, merchant, level),
                title
        ));

        if (containerId.isPresent() && player.containerMenu instanceof ServerReversalMenu menu) {
            menu.sendInitialOffers();
            return true;
        }
        return false;
    }
}
