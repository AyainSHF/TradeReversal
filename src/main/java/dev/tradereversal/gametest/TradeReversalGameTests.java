package dev.tradereversal.gametest;

import com.mojang.authlib.GameProfile;
import dev.tradereversal.TradeReversalMod;
import dev.tradereversal.registry.ModRegistries;
import dev.tradereversal.trade.PendingPayouts;
import dev.tradereversal.trade.ServerReversalMenu;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * In-game tests for the real menu, accounting and attachment lifecycle. They run with
 * {@code gradlew runGameTestServer} using the empty template in data/tradereversal.
 */
@GameTestHolder(TradeReversalMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeReversalGameTests {
    private static final int XP = 7;

    private TradeReversalGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void singleInputReversesAndRestores(GameTestHelper helper) {
        ServerPlayer player = newTestPlayer(helper);
        equipBrooch(player);

        TestMerchant merchant = new TestMerchant(List.of(
                new MerchantOffer(new ItemCost(Items.CARROT, 24), new ItemStack(Items.EMERALD),
                        6, XP, 0.0F)
        ));
        open(merchant, player);
        ServerReversalMenu menu = (ServerReversalMenu) player.containerMenu;

        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 64));
        menu.tryMoveItems(0);
        assertEquals(64, menu.slots.get(0).getItem().getCount(),
                "vanilla-style auto-fill moves the whole matching stack");
        assertStack(menu.slots.get(2).getItem(), Items.CARROT, 24);

        ItemStack first = takeResult(menu, player);
        assertStack(first, Items.CARROT, 24);
        assertEquals(1, merchant.offers.get(0).getUses());
        assertEquals(XP, merchant.xp);
        assertEquals(63, menu.slots.get(0).getItem().getCount(), "extra payment stays in the slot");
        assertTrue(PendingPayouts.get(player).isEmpty(), "single output needs no pending payout");

        player.closeContainer();
        assertEquals(63, player.getInventory().countItem(Items.EMERALD));
        assertEquals(24, player.getInventory().countItem(Items.CARROT));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void twoInputsUseFinalPriceNbtAndTwoStageOutput(GameTestHelper helper) {
        ServerPlayer player = newTestPlayer(helper);
        equipBrooch(player);

        ItemStack expectedPayment = new ItemStack(Items.ENCHANTED_BOOK);
        expectedPayment.set(DataComponents.CUSTOM_NAME, Component.literal("field manual"));
        CompoundTag custom = new CompoundTag();
        custom.putString("tradereversal_test", "keep this");
        expectedPayment.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));

        ItemStack secondOutput = new ItemStack(Items.BOOK, 2);
        secondOutput.set(DataComponents.CUSTOM_NAME, Component.literal("second output"));

        MerchantOffer offer = new MerchantOffer(
                new ItemCost(Items.EMERALD, 24), Optional.of(cost(secondOutput)),
                expectedPayment.copy(), 5, XP, 0.0F
        );
        offer.setSpecialPriceDiff(-5);
        TestMerchant merchant = new TestMerchant(List.of(offer));
        open(merchant, player);
        ServerReversalMenu menu = (ServerReversalMenu) player.containerMenu;

        // A plain enchanted book is the same item ID but not the same final result.
        player.getInventory().setItem(0, new ItemStack(Items.ENCHANTED_BOOK));
        menu.tryMoveItems(0);
        assertTrue(menu.slots.get(0).getItem().isEmpty(), "near-match payment must not be accepted");
        assertTrue(menu.slots.get(2).getItem().isEmpty(), "no preview without the exact payment");

        player.getInventory().setItem(0, expectedPayment.copy());
        menu.tryMoveItems(0);
        assertEquals(1, menu.slots.get(0).getItem().getCount());
        assertStack(menu.slots.get(2).getItem(), Items.EMERALD, 19);

        ItemStack first = takeResult(menu, player);
        assertStack(first, Items.EMERALD, 19);
        assertEquals(1, merchant.offers.get(0).getUses(), "first take is exactly one completed trade");
        assertEquals(XP, merchant.xp);
        assertEquals(1, PendingPayouts.get(player).stacks().size(), "second output is now owed");
        assertTrue(menu.slots.get(0).getItem().isEmpty(), "no second payment");
        assertStack(menu.slots.get(2).getItem(), Items.BOOK, 2);
        assertTrue(menu.slots.get(2).getItem().has(DataComponents.CUSTOM_NAME));

        ItemStack second = takeResult(menu, player);
        assertStack(second, Items.BOOK, 2);
        assertEquals(1, merchant.offers.get(0).getUses(), "second batch does not use the offer again");
        assertEquals(XP, merchant.xp);
        assertTrue(PendingPayouts.get(player).isEmpty());
        assertFalse(menu.slots.get(2).hasItem());

        player.closeContainer();
        assertEquals(19, player.getInventory().countItem(Items.EMERALD));
        assertEquals(2, player.getInventory().countItem(Items.BOOK));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void pendingBatchSurvivesUnequipAndClose(GameTestHelper helper) {
        ServerPlayer player = newTestPlayer(helper);
        equipBrooch(player);

        ItemStack costB = new ItemStack(Items.PAPER, 3);
        costB.set(DataComponents.CUSTOM_NAME, Component.literal("owed papers"));
        MerchantOffer offer = new MerchantOffer(
                new ItemCost(Items.EMERALD, 8), Optional.of(cost(costB)),
                new ItemStack(Items.DIAMOND), 4, XP, 0.0F
        );
        TestMerchant merchant = new TestMerchant(List.of(offer));
        open(merchant, player);
        ServerReversalMenu menu = (ServerReversalMenu) player.containerMenu;
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
        menu.tryMoveItems(0);
        assertStack(menu.slots.get(2).getItem(), Items.EMERALD, 8);

        takeResult(menu, player);
        assertTrue(PendingPayouts.get(player).stacks().size() == 1);
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio("body", 0, ItemStack.EMPTY);
        menu.validateOpenMenu(false);
        assertTrue(player.containerMenu == menu, "an owed payout keeps the settlement screen alive");

        // Closing with the brooch removed must deliver the paid second batch.
        player.closeContainer();
        assertTrue(PendingPayouts.get(player).isEmpty());
        assertEquals(3, player.getInventory().countItem(Items.PAPER));
        assertEquals(1, merchant.offers.get(0).getUses());
        assertEquals(XP, merchant.xp);

        // A new vanilla menu opened without the brooch must stay vanilla.
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, Component.literal("normal"), 1);
        assertTrue(player.containerMenu instanceof MerchantMenu);
        assertFalse(player.containerMenu instanceof ServerReversalMenu);
        player.closeContainer();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void switchingTradesReturnsPaymentWithoutDuplicating(GameTestHelper helper) {
        ServerPlayer player = newTestPlayer(helper);
        equipBrooch(player);

        TestMerchant merchant = new TestMerchant(List.of(
                new MerchantOffer(new ItemCost(Items.CARROT, 24), new ItemStack(Items.EMERALD),
                        6, XP, 0.0F),
                new MerchantOffer(new ItemCost(Items.EMERALD, 5), Optional.of(new ItemCost(Items.PAPER, 1)),
                        new ItemStack(Items.BOOK), 6, XP, 0.0F)
        ));
        open(merchant, player);
        ServerReversalMenu menu = (ServerReversalMenu) player.containerMenu;
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 64));
        player.getInventory().setItem(1, new ItemStack(Items.BOOK, 1));

        menu.tryMoveItems(0);
        takeResult(menu, player);
        assertEquals(63, menu.slots.get(0).getItem().getCount());
        assertEquals(0, player.getInventory().countItem(Items.EMERALD));

        // Switching trades returns the whole payment stack, then fills the new payment.
        menu.tryMoveItems(1);
        assertTrue(menu.slots.get(0).getItem().is(Items.BOOK));
        assertEquals(1, menu.slots.get(0).getItem().getCount());
        assertStack(menu.slots.get(2).getItem(), Items.EMERALD, 5);
        assertEquals(63, player.getInventory().countItem(Items.EMERALD),
                "the returned payment must exist exactly once");
        assertEquals(0, player.getInventory().countItem(Items.BOOK));

        takeResult(menu, player);
        assertTrue(PendingPayouts.get(player).stacks().size() == 1);
        assertStack(menu.slots.get(2).getItem(), Items.PAPER, 1);
        takeResult(menu, player);
        assertTrue(PendingPayouts.get(player).isEmpty());
        assertEquals(1, merchant.offers.get(1).getUses());
        assertEquals(1, merchant.offers.get(0).getUses());
        assertEquals(2 * XP, merchant.xp);
        player.closeContainer();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nonWearerNeverGetsTheReversedMenu(GameTestHelper helper) {
        ServerPlayer player = newTestPlayer(helper);
        TestMerchant merchant = new TestMerchant(List.of(
                new MerchantOffer(new ItemCost(Items.CARROT, 24), new ItemStack(Items.EMERALD), 4, XP, 0.0F)
        ));
        open(merchant, player);

        assertTrue(player.containerMenu instanceof MerchantMenu);
        assertFalse(player.containerMenu instanceof ServerReversalMenu);
        assertEquals(new ItemStack(Items.EMERALD).getItem(), merchant.offers.get(0).getResult().getItem());
        player.closeContainer();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void desertPyramidLootHasIndependentTenPercentBrooch(GameTestHelper helper) {
        LootTable pyramid = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(
                Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("archaeology/desert_pyramid")));
        LootParams params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.ARCHAEOLOGY);

        int samples = 5000;
        int brooches = 0;
        for (int seed = 0; seed < samples; seed++) {
            for (ItemStack stack : pyramid.getRandomItems(params, seed)) {
                if (stack.is(ModRegistries.TRADE_REVERSAL_BROOCH.get())) {
                    if (stack.getCount() != 1) {
                        throw new AssertionError("Dropped brooch must have count 1");
                    }
                    brooches++;
                }
            }
        }
        if (brooches <= 380 || brooches >= 620) {
            throw new AssertionError("Expected about 10% of 5000 desert pyramid samples, got " + brooches);
        }

        LootTable desertWell = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(
                Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("archaeology/desert_well")));
        for (int seed = 0; seed < 1000; seed++) {
            if (desertWell.getRandomItems(params, seed).stream()
                    .anyMatch(stack -> stack.is(ModRegistries.TRADE_REVERSAL_BROOCH.get()))) {
                throw new AssertionError("Brooch dropped outside the desert pyramid archaeology table");
            }
        }
        helper.succeed();
    }

    /**
     * A real ServerPlayer with a no-op packet listener, without joining the player list.
     * Joining would make Curios try to send a play-phase payload to the test's embedded
     * connection during a datapack sync, which is unrelated to the menu behavior tested.
     */
    private static ServerPlayer newTestPlayer(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(
                new GameProfile(UUID.randomUUID(), "test-reversal"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
                cookie.gameProfile(), cookie.clientInformation());
        try {
            Class<?> handler = Class.forName(
                    "net.neoforged.neoforge.common.util.FakePlayer$FakePlayerNetHandler");
            var constructor = handler.getDeclaredConstructor(MinecraftServer.class, ServerPlayer.class);
            constructor.setAccessible(true);
            constructor.newInstance(server, player);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException("Could not install the no-op test connection", exception);
        }
        return player;
    }

    private static void equipBrooch(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(
                "body", 0, new ItemStack(ModRegistries.TRADE_REVERSAL_BROOCH.get()));
    }

    private static ItemCost cost(ItemStack stack) {
        return new ItemCost(stack.getItemHolder(), stack.getCount(),
                DataComponentPredicate.allOf(stack.getComponents()), stack.copy());
    }

    private static void open(TestMerchant merchant, ServerPlayer player) {
        merchant.setTradingPlayer(player);
        merchant.openTradingScreen(player, Component.literal("reversal test"), 1);
    }

    private static ItemStack takeResult(ServerReversalMenu menu, ServerPlayer player) {
        ItemStack shown = menu.slots.get(2).getItem().copy();
        ItemStack taken = menu.slots.get(2).safeTake(shown.getCount(), Integer.MAX_VALUE, player);
        if (!taken.isEmpty()) {
            player.getInventory().placeItemBackInInventory(taken.copy());
        }
        return taken;
    }

    private static void assertStack(ItemStack stack, net.minecraft.world.item.Item item, int count) {
        if (stack.isEmpty() || !stack.is(item) || stack.getCount() != count) {
            throw new AssertionError("Expected " + count + " " + item + ", got " + stack);
        }
    }

    private static void assertTrue(boolean condition) {
        assertTrue(condition, "");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition) {
        assertTrue(!condition);
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertEquals(Object expected, Object actual) {
        assertEquals(expected, actual, "");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static final class TestMerchant implements Merchant {
        private final MerchantOffers offers;
        private int xp;
        private net.minecraft.world.entity.player.Player tradingPlayer;

        private TestMerchant(List<MerchantOffer> offers) {
            this.offers = new MerchantOffers();
            this.offers.addAll(offers);
        }

        @Override
        public void setTradingPlayer(net.minecraft.world.entity.player.Player player) {
            this.tradingPlayer = player;
        }

        @Override
        public net.minecraft.world.entity.player.Player getTradingPlayer() {
            return this.tradingPlayer;
        }

        @Override
        public MerchantOffers getOffers() {
            return this.offers;
        }

        @Override
        public void overrideOffers(MerchantOffers offers) {
            this.offers.clear();
            this.offers.addAll(offers);
        }

        @Override
        public void notifyTrade(MerchantOffer offer) {
            offer.increaseUses();
            this.xp += offer.getXp();
        }

        @Override
        public void notifyTradeUpdated(ItemStack stack) {
        }

        @Override
        public int getVillagerXp() {
            return this.xp;
        }

        @Override
        public void overrideXp(int xp) {
            this.xp = xp;
        }

        @Override
        public boolean showProgressBar() {
            return false;
        }

        @Override
        public SoundEvent getNotifyTradeSound() {
            return SoundEvents.VILLAGER_YES;
        }

        @Override
        public boolean isClientSide() {
            return false;
        }
    }
}
