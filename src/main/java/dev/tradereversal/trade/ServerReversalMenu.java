package dev.tradereversal.trade;

import dev.tradereversal.TradeReversalMod;
import dev.tradereversal.curios.CuriosWear;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Server-side merchant menu for a player wearing the brooch.
 *
 * <p>The vanilla client keeps using {@link plain MerchantMenu} and
 * {@code MerchantScreen}. Reversed offers are sent through the standard merchant offers
 * packet, while this menu owns the exact payment checks, the two-stage output and the
 * original merchant's accounting.</p>
 */
public final class ServerReversalMenu extends MerchantMenu {
    private final ServerPlayer serverPlayer;
    private final Merchant merchant;
    private final PaymentContainer payments;
    private final ResultSlot resultSlot;

    private List<Quote> quotes = List.of();
    private MerchantOffers displayedOffers = new MerchantOffers();
    private int selectedIndex = -1;
    @Nullable
    private Quote activeQuote;
    private int previewXp;

    private int syncedLevel;
    private int syncedXp;
    private boolean syncedShowProgress;
    private boolean syncedCanRestock;

    private boolean initialized;
    private boolean busy;
    private boolean pushDeferred;

    public ServerReversalMenu(int containerId, net.minecraft.world.entity.player.Inventory inventory,
                              ServerPlayer serverPlayer, Merchant merchant, int level) {
        super(containerId, inventory, merchant);
        this.serverPlayer = serverPlayer;
        this.merchant = merchant;
        this.payments = new PaymentContainer(this);
        this.resultSlot = new ResultSlot(this, RESULT_SLOT, 220, 37);

        replaceTopSlot(PAYMENT1_SLOT, new PaymentSlot(this.payments, 0, 136, 37, this));
        replaceTopSlot(PAYMENT2_SLOT, new PaymentSlot(this.payments, 1, 162, 37, this));
        replaceTopSlot(RESULT_SLOT, this.resultSlot);

        this.syncedLevel = level;
        this.syncedXp = merchant.getVillagerXp();
        this.syncedShowProgress = merchant.showProgressBar();
        this.syncedCanRestock = merchant.canRestock();
        super.setMerchantLevel(level);
        super.setShowProgressBar(this.syncedShowProgress);
        super.setCanRestock(this.syncedCanRestock);

        if (!this.rebuildView()) {
            throw new IllegalStateException("Opened reversal menu without a reversible offer");
        }
        this.initialized = true;
    }

    private void replaceTopSlot(int index, Slot replacement) {
        replacement.index = index;
        this.slots.set(index, replacement);
    }

    // ---------------------------------------------------------------------
    // Offer view and packet synchronization
    // ---------------------------------------------------------------------

    public static boolean canHandleAllOffers(Merchant merchant) {
        for (MerchantOffer offer : merchant.getOffers()) {
            if (TradeInversion.reverse(offer.getCostA(), offer.getCostB(), offer.assemble()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean rebuildView() {
        List<Quote> rebuilt = new ArrayList<>();
        MerchantOffers offers = new MerchantOffers();
        List<MerchantOffer> sourceOffers = this.merchant.getOffers();
        for (int index = 0; index < sourceOffers.size(); index++) {
            MerchantOffer source = sourceOffers.get(index);
            Optional<TradeInversion.Reversal> reversed =
                    TradeInversion.reverse(source.getCostA(), source.getCostB(), source.assemble());
            if (reversed.isEmpty()) {
                return false;
            }
            Quote quote = new Quote(index, source, reversed.get().payment(), reversed.get().outputs(),
                    source.getUses(), source.getMaxUses(), source.getXp());
            rebuilt.add(quote);
            offers.add(quote.asDisplayOffer());
        }
        this.quotes = List.copyOf(rebuilt);
        this.displayedOffers = offers;
        return true;
    }

    public void sendInitialOffers() {
        if (!this.initialized) {
            return;
        }
        this.sendOffersPacket();
    }

    private void sendOffersPacket() {
        if (this.serverPlayer.containerMenu != this) {
            return;
        }
        MerchantOffers snapshot = new MerchantOffers();
        snapshot.addAll(this.displayedOffers);
        this.serverPlayer.connection.send(new ClientboundMerchantOffersPacket(
                this.containerId,
                snapshot,
                this.syncedLevel,
                this.syncedXp,
                this.syncedShowProgress,
                this.syncedCanRestock
        ));
    }

    @Override
    public MerchantOffers getOffers() {
        return this.displayedOffers;
    }

    @Override
    public int getFutureTraderXp() {
        return this.previewXp;
    }

    @Override
    public int getTraderXp() {
        return this.syncedXp;
    }

    /**
     * Called by the ServerPlayer mixin when vanilla or a mod tries to replace offers.
     * The original push is cancelled and the per-player reversed view is sent instead.
     */
    public void onOriginalOffersPushed(int level, int xp, boolean showProgress, boolean canRestock) {
        this.syncedLevel = level;
        this.syncedXp = xp;
        this.syncedShowProgress = showProgress;
        this.syncedCanRestock = canRestock;
        super.setMerchantLevel(level);
        super.setShowProgressBar(showProgress);
        super.setCanRestock(canRestock);

        if (this.busy) {
            this.pushDeferred = true;
            return;
        }
        if (!PendingPayouts.get(this.serverPlayer).isEmpty()) {
            // A completed trade owns the output slot until its later batches are claimed.
            // The fresh source list is picked up when that settlement finishes.
            this.pushDeferred = true;
            return;
        }
        this.resyncView(-1);
    }

    // ---------------------------------------------------------------------
    // Selection and payment handling
    // ---------------------------------------------------------------------

    @Override
    public void setSelectionHint(int currentRecipeIndex) {
        this.selectedIndex = currentRecipeIndex;
    }

    @Override
    public void slotsChanged(Container inventory) {
        // The only slots that matter are the two payment slots. They call
        // refreshPreview directly through PaymentContainer.setChanged.
    }

    @Override
    public void tryMoveItems(int selectedMerchantRecipe) {
        if (this.busy || !CuriosWear.isWearingBrooch(this.serverPlayer)) {
            return;
        }
        if (!PendingPayouts.get(this.serverPlayer).isEmpty()) {
            // The vanilla client may recalculate its output slot after a trade-button
            // click. Reassert the already-paid batch after rejecting the selection.
            this.restorePendingDisplayOnClient();
            return;
        }
        if (selectedMerchantRecipe < 0 || selectedMerchantRecipe >= this.quotes.size()) {
            return;
        }

        this.busy = true;
        try {
            this.returnPaymentsToInventory();
            if (!this.rebuildView() || selectedMerchantRecipe >= this.quotes.size()) {
                this.activeQuote = null;
                this.setPreview(ItemStack.EMPTY, 0);
                return;
            }

            this.selectedIndex = selectedMerchantRecipe;
            Quote selected = this.quotes.get(selectedMerchantRecipe);
            this.activeQuote = selected;
            if (this.payments.isEmpty()) {
                this.fillPaymentFromInventory(selected.payment);
            }
            this.refreshPreviewLocked();
        } finally {
            this.busy = false;
        }
        this.sendOffersPacket();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        super.clicked(slotId, button, clickType, player);
        if (!this.busy && player == this.serverPlayer
                && this.serverPlayer.containerMenu == this
                && !PendingPayouts.get(this.serverPlayer).isEmpty()) {
            // Vanilla's client-side MerchantContainer.updateSellItem can clear its
            // output slot when a stale payment click is attempted. The server remains
            // authoritative and re-sends the paid batch after any such attempt.
            this.restorePendingDisplayOnClient();
        }
    }

    private void restorePendingDisplayOnClient() {
        if (this.serverPlayer.containerMenu != this) {
            return;
        }
        PendingPayout pending = PendingPayouts.get(this.serverPlayer);
        if (pending.isEmpty()) {
            return;
        }
        ItemStack next = pending.stacks().get(0).copy();
        this.resultSlot.setDisplay(next);
        this.previewXp = 0;
        this.serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                this.containerId, this.incrementStateId(), RESULT_SLOT, next
        ));
    }

    private void returnPaymentsToInventory() {
        for (int i = 0; i < this.payments.getContainerSize(); i++) {
            ItemStack stack = this.payments.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            // Vanilla MerchantMenu.tryMoveItems returns payments into the player's
            // inventory in reverse order. The client predicts this move locally before
            // the selection packet arrives, so doing it forward here leaves the
            // client-predicted stack in a different slot and looks like a duplicate
            // until the next full inventory sync.
            this.moveItemStackTo(remaining, 3, 39, true);
            this.payments.setItem(i, remaining);
        }
    }

    /**
     * Auto-fills the reverse payment like vanilla's trade button does. Only an exact
     * item+components match is considered; the count may be larger than one payment.
     */
    private void fillPaymentFromInventory(ItemStack expected) {
        if (expected.isEmpty()) {
            return;
        }
        ItemStack inSlot = this.payments.getItem(0);
        if (!inSlot.isEmpty() && !ItemStack.isSameItemSameComponents(inSlot, expected)) {
            return;
        }

        for (int i = 3; i < 39; i++) {
            ItemStack current = this.payments.getItem(0);
            int space = expected.getMaxStackSize() - current.getCount();
            if (space <= 0) {
                break;
            }

            ItemStack candidate = this.slots.get(i).getItem();
            if (candidate.isEmpty() || !ItemStack.isSameItemSameComponents(candidate, expected)) {
                continue;
            }

            int moved = Math.min(space, candidate.getCount());
            ItemStack part = candidate.split(moved);
            this.slots.get(i).setChanged();
            if (current.isEmpty()) {
                this.payments.setItem(0, part);
            } else {
                current.grow(part.getCount());
                this.payments.setChanged();
            }
        }
    }

    private void onPaymentsChanged() {
        if (this.busy || !this.initialized) {
            return;
        }
        this.refreshPreview();
    }

    private boolean canPlaceInPayment(int slot, ItemStack stack) {
        if (slot != 0 || this.busy || this.activeQuote == null
                || !CuriosWear.isWearingBrooch(this.serverPlayer)
                || !PendingPayouts.get(this.serverPlayer).isEmpty()) {
            return false;
        }
        return !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, this.activeQuote.payment());
    }

    private boolean canPickupPayment(int slot) {
        return !this.busy && PendingPayouts.get(this.serverPlayer).isEmpty();
    }

    private boolean paymentSatisfies(Quote quote) {
        return this.payments.getItem(1).isEmpty()
                && ItemStackRules.containsPayment(this.payments.getItem(0), quote.payment());
    }

    private void refreshPreview() {
        if (this.busy || !this.initialized) {
            return;
        }
        this.refreshPreviewLocked();
    }

    private void refreshPreviewLocked() {
        PendingPayout payout = PendingPayouts.get(this.serverPlayer);
        if (!payout.isEmpty()) {
            this.setPreview(payout.stacks().get(0).copy(), 0);
            return;
        }

        if (this.activeQuote == null || !CuriosWear.isWearingBrooch(this.serverPlayer)
                || !this.quoteIsPresent(this.activeQuote)
                || !this.paymentSatisfies(this.activeQuote)) {
            this.setPreview(ItemStack.EMPTY, 0);
            return;
        }

        this.setPreview(this.activeQuote.outputs().get(0).copy(), this.activeQuote.xp());
    }

    private void setPreview(ItemStack stack, int xp) {
        this.resultSlot.setDisplay(stack);
        this.previewXp = xp;
    }

    private boolean quoteIsPresent(Quote quote) {
        List<MerchantOffer> current = this.merchant.getOffers();
        return quote.index() >= 0 && quote.index() < current.size()
                && current.get(quote.index()) == quote.source();
    }

    @Nullable
    private Quote freshQuote(Quote previous) {
        if (!this.quoteIsPresent(previous) || previous.source().isOutOfStock()) {
            return null;
        }
        MerchantOffer source = previous.source();
        Optional<TradeInversion.Reversal> reversed =
                TradeInversion.reverse(source.getCostA(), source.getCostB(), source.assemble());
        if (reversed.isEmpty()) {
            return null;
        }
        return new Quote(previous.index(), source, reversed.get().payment(), reversed.get().outputs(),
                source.getUses(), source.getMaxUses(), source.getXp());
    }

    @Nullable
    private Quote validatedActiveQuote() {
        Quote snapshot = this.activeQuote;
        if (snapshot == null || !CuriosWear.isWearingBrooch(this.serverPlayer)
                || !PendingPayouts.get(this.serverPlayer).isEmpty()) {
            return null;
        }
        Quote fresh = this.freshQuote(snapshot);
        if (fresh == null || !sameTradeValues(snapshot, fresh) || !this.paymentSatisfies(snapshot)) {
            return null;
        }
        return fresh;
    }

    private static boolean sameTradeValues(Quote first, Quote second) {
        if (first.source() != second.source() || first.index() != second.index()
                || first.uses() != second.uses() || first.maxUses() != second.maxUses()
                || first.xp() != second.xp()
                || !ItemStackRules.sameStack(first.payment(), second.payment())
                || first.outputs().size() != second.outputs().size()) {
            return false;
        }
        for (int i = 0; i < first.outputs().size(); i++) {
            if (!ItemStackRules.sameStack(first.outputs().get(i), second.outputs().get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Rebuilds quotes from the merchant's unmodified source list, optionally keeping
     * the same selected index. Called after a transaction, a source refresh, or when an
     * old price snapshot is detected.
     */
    private void resyncView(int keepIndex) {
        if (this.busy) {
            this.pushDeferred = true;
            return;
        }

        this.busy = true;
        boolean rebuilt;
        try {
            this.activeQuote = null;
            rebuilt = this.rebuildView();
            if (rebuilt && keepIndex >= 0 && keepIndex < this.quotes.size()
                    && PendingPayouts.get(this.serverPlayer).isEmpty()) {
                this.selectedIndex = keepIndex;
                this.activeQuote = this.quotes.get(keepIndex);
            } else {
                this.selectedIndex = -1;
            }
            this.refreshPreviewLocked();
        } finally {
            this.busy = false;
        }

        if (!rebuilt) {
            TradeReversalMod.LOGGER.warn("Merchant {} no longer has only reversible offers; closing the reversal menu for {}",
                    this.merchant.getClass().getName(), this.serverPlayer.getGameProfile().getName());
            this.serverPlayer.closeContainer();
            return;
        }

        this.sendOffersPacket();
        this.pushDeferred = false;
    }

    // ---------------------------------------------------------------------
    // Taking outputs
    // ---------------------------------------------------------------------

    private boolean canTakeResult(Player player) {
        if (this.busy || player != this.serverPlayer || !this.resultSlot.hasDisplay()) {
            return false;
        }
        if (!PendingPayouts.get(this.serverPlayer).isEmpty()) {
            return true;
        }
        if (this.validatedActiveQuote() == null) {
            if (CuriosWear.isWearingBrooch(this.serverPlayer) && this.activeQuote != null) {
                this.resyncView(this.selectedIndex);
            }
            return false;
        }
        return true;
    }

    private void onResultTaken(Player player, ItemStack takenStack) {
        if (player != this.serverPlayer || this.busy) {
            return;
        }

        PendingPayout pendingBefore = PendingPayouts.get(this.serverPlayer);
        if (!pendingBefore.isEmpty()) {
            this.claimPending(takenStack, pendingBefore);
            return;
        }

        Quote validated = this.validatedActiveQuote();
        if (validated == null || validated.outputs().isEmpty()
                || !ItemStackRules.sameStack(takenStack, validated.outputs().get(0))) {
            this.refreshPreview();
            return;
        }

        this.completeFirstTake(validated);
    }

    private void completeFirstTake(Quote validated) {
        this.busy = true;
        List<ItemStack> remaining;
        try {
            this.payments.removeItem(0, validated.payment().getCount());
            this.merchant.notifyTrade(validated.source());
            this.serverPlayer.awardStat(Stats.TRADED_WITH_VILLAGER);
            this.syncedXp = this.merchant.getVillagerXp();
            this.activeQuote = null;
            // Keep the selected row so a leftover payment stack can immediately preview
            // the next trade, just like a vanilla merchant.
            this.selectedIndex = validated.index();

            remaining = validated.outputs().subList(1, validated.outputs().size()).stream()
                    .map(ItemStack::copy).toList();
            PendingPayouts.set(this.serverPlayer, remaining);
            if (remaining.isEmpty()) {
                this.setPreview(ItemStack.EMPTY, 0);
            } else {
                this.setPreview(remaining.get(0).copy(), 0);
            }
        } finally {
            this.busy = false;
        }

        if (remaining.isEmpty()) {
            this.resyncView(validated.index());
        } else {
            // The subsequent batches are now a paid entitlement. Do not resend the offer
            // list yet: the vanilla client would recalculate its empty output slot.
            this.pushDeferred = false;
        }
    }

    private void claimPending(ItemStack takenStack, PendingPayout pendingBefore) {
        List<ItemStack> remaining = new ArrayList<>(pendingBefore.stacks());
        if (remaining.isEmpty() || !ItemStackRules.sameStack(takenStack, remaining.get(0))) {
            this.refreshPreview();
            return;
        }

        remaining.remove(0);
        PendingPayouts.set(this.serverPlayer, remaining);
        if (remaining.isEmpty()) {
            this.setPreview(ItemStack.EMPTY, 0);
            this.resyncView(this.selectedIndex);
        } else {
            this.setPreview(remaining.get(0).copy(), 0);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (player != this.serverPlayer || index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        if (index == RESULT_SLOT) {
            if (!slot.mayPickup(player)) {
                return ItemStack.EMPTY;
            }
            ItemStack offered = slot.getItem().copy();
            if (!this.canFitEntireStack(offered, 3, 39)) {
                return ItemStack.EMPTY;
            }
            ItemStack toMove = offered.copy();
            if (!this.moveItemStackTo(toMove, 3, 39, true)) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = this.resultSlot.remove(offered.getCount());
            if (taken.isEmpty()) {
                return ItemStack.EMPTY;
            }
            this.resultSlot.onTake(player, taken);
            return taken;
        }

        ItemStack original = slot.getItem().copy();
        ItemStack moving = original.copy();
        boolean moved;
        if (index == PAYMENT1_SLOT || index == PAYMENT2_SLOT) {
            if (!slot.mayPickup(player)) {
                return ItemStack.EMPTY;
            }
            moved = this.moveItemStackTo(moving, 3, 39, false);
        } else if (index >= 3 && index < 30) {
            moved = this.moveItemStackTo(moving, 30, 39, false);
        } else if (index >= 30 && index < 39) {
            moved = this.moveItemStackTo(moving, 3, 30, false);
        } else {
            return ItemStack.EMPTY;
        }

        if (!moved) {
            return ItemStack.EMPTY;
        }
        int movedCount = original.getCount() - moving.getCount();
        if (movedCount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = slot.remove(movedCount);
        if (slot.getItem().isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, original);
        }
        return original.copyWithCount(movedCount);
    }

    private boolean canFitEntireStack(ItemStack stack, int start, int end) {
        int capacity = 0;
        for (int i = start; i < end && capacity < stack.getCount(); i++) {
            Slot slot = this.slots.get(i);
            ItemStack existing = slot.getItem();
            if (existing.isEmpty()) {
                if (slot.mayPlace(stack)) {
                    capacity += Math.min(slot.getMaxStackSize(stack), stack.getCount());
                }
            } else if (ItemStack.isSameItemSameComponents(existing, stack)
                    && slot.mayPlace(stack)) {
                capacity += Math.min(slot.getMaxStackSize(stack) - existing.getCount(), stack.getCount());
            }
        }
        return capacity >= stack.getCount();
    }

    /**
     * Called every server tick for an open reversal menu.
     */
    public void validateOpenMenu(boolean wearing) {
        if (this.busy || this.serverPlayer.containerMenu != this) {
            return;
        }
        PendingPayout pending = PendingPayouts.get(this.serverPlayer);
        if (!pending.isEmpty()) {
            // Owed outputs belong to the player regardless of current equipment. The
            // client-side paid-result shim keeps the batch visible; closing delivers it.
            return;
        }
        if (!wearing) {
            this.serverPlayer.closeContainer();
            return;
        }

        if (this.activeQuote != null) {
            Quote fresh = this.freshQuote(this.activeQuote);
            if (fresh == null || !sameTradeValues(this.activeQuote, fresh)) {
                this.resyncView(this.selectedIndex);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Closing and cleanup
    // ---------------------------------------------------------------------

    @Override
    public void removed(Player player) {
        if (player == this.serverPlayer) {
            this.busy = true;
            try {
                if (this.serverPlayer.isAlive()) {
                    PendingPayouts.deliverAll(this.serverPlayer);
                }
                for (int i = 0; i < this.payments.getContainerSize(); i++) {
                    ItemStack stack = this.payments.getItem(i);
                    this.payments.setItem(i, ItemStack.EMPTY);
                    if (!stack.isEmpty()) {
                        if (this.serverPlayer.isAlive()) {
                            this.serverPlayer.getInventory().placeItemBackInInventory(stack);
                        } else {
                            this.serverPlayer.drop(stack, false);
                        }
                    }
                }
                this.resultSlot.setDisplay(ItemStack.EMPTY);
                this.previewXp = 0;
                this.activeQuote = null;
                this.initialized = false;
            } finally {
                this.busy = false;
            }
        }
        super.removed(player);
    }

    // ---------------------------------------------------------------------
    // Value object and custom slots
    // ---------------------------------------------------------------------

    private record Quote(int index, MerchantOffer source, ItemStack payment, List<ItemStack> outputs,
                         int uses, int maxUses, int xp) {
        private MerchantOffer asDisplayOffer() {
            ItemStack stack = this.payment;
            ItemCost cost = new ItemCost(stack.getItemHolder(), stack.getCount(),
                    DataComponentPredicate.allOf(stack.getComponents()), stack.copy());
            return new MerchantOffer(cost, Optional.empty(), this.outputs.get(0).copy(),
                    this.uses, this.maxUses, this.xp, 0.0F, 0);
        }
    }

    private static final class PaymentSlot extends Slot {
        private final ServerReversalMenu menu;

        private PaymentSlot(Container container, int slot, int x, int y, ServerReversalMenu menu) {
            super(container, slot, x, y);
            this.menu = menu;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.menu.canPlaceInPayment(this.getContainerSlot(), stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return this.menu.canPickupPayment(this.getContainerSlot());
        }
    }

    private static final class PaymentContainer implements Container {
        private final ServerReversalMenu menu;
        private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);

        private PaymentContainer(ServerReversalMenu menu) {
            this.menu = menu;
        }

        @Override
        public int getContainerSize() {
            return 2;
        }

        @Override
        public boolean isEmpty() {
            return this.items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return this.items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack removed = ContainerHelper.removeItem(this.items, slot, amount);
            if (!removed.isEmpty()) {
                this.menu.onPaymentsChanged();
            }
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(this.items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            this.items.set(slot, stack);
            stack.limitSize(this.getMaxStackSize(stack));
            this.menu.onPaymentsChanged();
        }

        @Override
        public void setChanged() {
            this.menu.onPaymentsChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return this.menu.stillValid(player);
        }

        @Override
        public void clearContent() {
            this.items.clear();
        }
    }

    private static final class ResultSlot extends Slot {
        private final ServerReversalMenu menu;
        private ItemStack display = ItemStack.EMPTY;

        private ResultSlot(ServerReversalMenu menu, int slot, int x, int y) {
            super(new net.minecraft.world.SimpleContainer(1), slot, x, y);
            this.menu = menu;
        }

        private void setDisplay(ItemStack stack) {
            this.display = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        }

        private boolean hasDisplay() {
            return !this.display.isEmpty();
        }

        @Override
        public ItemStack getItem() {
            return this.display;
        }

        @Override
        public boolean hasItem() {
            return !this.display.isEmpty();
        }

        @Override
        public ItemStack remove(int amount) {
            ItemStack removed = this.display.copy();
            this.display = ItemStack.EMPTY;
            return removed;
        }

        @Override
        public void set(ItemStack stack) {
            this.setDisplay(stack);
        }

        @Override
        public void setByPlayer(ItemStack newStack) {
            this.setDisplay(newStack);
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            this.setDisplay(newStack);
        }

        @Override
        public void setChanged() {
            // Display is synchronized through getItem in broadcastChanges; there is no
            // backing container to mark dirty.
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return this.hasDisplay() && this.menu.canTakeResult(player);
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            this.menu.onResultTaken(player, stack);
        }
    }
}
