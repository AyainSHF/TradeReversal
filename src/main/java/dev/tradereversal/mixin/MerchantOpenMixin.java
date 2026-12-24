package dev.tradereversal.mixin;

import dev.tradereversal.trade.ReversalTradeOpener;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla opening only for a brooch-wearing server player. The default
 * interface method is shared by villagers, wandering traders and modded merchants that
 * follow the vanilla trading flow.
 */
@Mixin(Merchant.class)
public interface MerchantOpenMixin {
    @Inject(method = "openTradingScreen", at = @At("HEAD"), cancellable = true)
    private void tradereversal$openWithReversal(Player player, Component displayName, int level, CallbackInfo callback) {
        if (player instanceof ServerPlayer serverPlayer) {
            Merchant merchant = (Merchant) (Object) this;
            if (ReversalTradeOpener.tryOpen(serverPlayer, merchant, displayName, level)) {
                callback.cancel();
            }
        }
    }
}
