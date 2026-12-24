package dev.tradereversal.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only presentation shim for the second, already-paid output batch.
 *
 * <p>Vanilla's {@code MerchantContainer.setItem(2, stack)} ends in
 * {@code setChanged() -> updateSellItem()}, which immediately clears a result when both
 * payment slots are empty. Our server intentionally sends that already-paid result this
 * way. Remember it and restore it after vanilla's recalculation as long as the same
 * offer list is still open and both payment slots remain empty.</p>
 */
@Mixin(MerchantContainer.class)
public abstract class MerchantContainerClientMixin {
    @Shadow
    @Final
    private Merchant merchant;

    @Shadow
    @Final
    private NonNullList<ItemStack> itemStacks;

    @Unique
    private ItemStack tradereversal$paidResult = ItemStack.EMPTY;

    @Unique
    private MerchantOffers tradereversal$paidResultOffers;

    @Inject(method = "setItem", at = @At("HEAD"))
    private void tradereversal$rememberPaidResult(int index, ItemStack stack, CallbackInfo callback) {
        if (index == 2 && !stack.isEmpty()
                && this.itemStacks.get(0).isEmpty()
                && this.itemStacks.get(1).isEmpty()) {
            this.tradereversal$paidResult = stack.copy();
            this.tradereversal$paidResultOffers = this.merchant.getOffers();
        }
    }

    @Inject(method = "updateSellItem", at = @At("RETURN"))
    private void tradereversal$restorePaidResult(CallbackInfo callback) {
        boolean noPayment = this.itemStacks.get(0).isEmpty() && this.itemStacks.get(1).isEmpty();
        boolean sameOffers = this.tradereversal$paidResultOffers == this.merchant.getOffers();

        if (noPayment && sameOffers && !this.tradereversal$paidResult.isEmpty()) {
            this.itemStacks.set(2, this.tradereversal$paidResult.copy());
        } else if (!noPayment || !sameOffers) {
            // A new trade has started, or the server replaced the offer list after
            // settlement. In either case the paid preview is no longer valid.
            this.tradereversal$paidResult = ItemStack.EMPTY;
            this.tradereversal$paidResultOffers = null;
        }
    }
}
