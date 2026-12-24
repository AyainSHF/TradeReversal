package dev.tradereversal.mixin;

import dev.tradereversal.trade.ServerReversalMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla restocks and other mods can push the merchant's original offer list back to
 * the client. Keep the per-player reversed view authoritative for a reversal menu.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerOffersMixin {
    @Inject(method = "sendMerchantOffers", at = @At("HEAD"), cancellable = true)
    private void tradereversal$sendReversedOffers(int containerId, MerchantOffers offers, int level,
                                                  int xp, boolean showProgress, boolean canRestock,
                                                  CallbackInfo callback) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (self.containerMenu instanceof ServerReversalMenu menu && self.containerMenu.containerId == containerId) {
            menu.onOriginalOffersPushed(level, xp, showProgress, canRestock);
            callback.cancel();
        }
    }
}
