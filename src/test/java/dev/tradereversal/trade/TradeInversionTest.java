package dev.tradereversal.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class TradeInversionTest {
    @Test
    void reversesSingleInputExample() {
        TradeInversion.Reversal reversal = TradeInversion.reverse(
                new ItemStack(Items.CARROT, 24), ItemStack.EMPTY, new ItemStack(Items.EMERALD)
        ).orElseThrow();

        assertTrue(ItemStackRules.sameStack(reversal.payment(), new ItemStack(Items.EMERALD)));
        assertEquals(1, reversal.outputs().size());
        assertTrue(ItemStackRules.sameStack(reversal.outputs().get(0), new ItemStack(Items.CARROT, 24)));
    }

    @Test
    void reversesTwoInputsInOriginalOrder() {
        ItemStack emerald = new ItemStack(Items.EMERALD, 17);
        ItemStack book = new ItemStack(Items.BOOK, 1);
        book.set(DataComponents.CUSTOM_NAME, Component.literal("field notes"));
        ItemStack result = new ItemStack(Items.ENCHANTED_BOOK);
        result.set(DataComponents.CUSTOM_NAME, Component.literal("bound volume"));

        TradeInversion.Reversal reversal = TradeInversion.reverse(emerald, book, result).orElseThrow();

        assertTrue(ItemStackRules.sameStack(reversal.payment(), result));
        assertEquals(2, reversal.outputs().size());
        assertTrue(ItemStackRules.sameStack(reversal.outputs().get(0), emerald));
        assertTrue(ItemStackRules.sameStack(reversal.outputs().get(1), book));
        assertEquals(Component.literal("bound volume"), reversal.payment().get(DataComponents.CUSTOM_NAME));
        assertEquals(Component.literal("field notes"),
                reversal.outputs().get(1).get(DataComponents.CUSTOM_NAME));
    }

    @Test
    void splitsCostsLargerThanOneLegalStackWithoutLosingCount() {
        ItemStack oversizedCost = new ItemStack(Items.EMERALD, 130);

        TradeInversion.Reversal reversal = TradeInversion.reverse(
                oversizedCost, new ItemStack(Items.BOOK, 3), new ItemStack(Items.PAPER, 2)
        ).orElseThrow();

        assertEquals(List.of(64, 64, 2, 3),
                reversal.outputs().stream().map(ItemStack::getCount).toList());
        assertEquals(133, reversal.outputs().stream().mapToInt(ItemStack::getCount).sum());
        assertTrue(reversal.outputs().stream().allMatch(stack -> stack.is(Items.EMERALD) || stack.is(Items.BOOK)));
    }

    @Test
    void rejectsPaymentThatCannotFitInOneStack() {
        Optional<TradeInversion.Reversal> reversal = TradeInversion.reverse(
                new ItemStack(Items.CARROT), ItemStack.EMPTY, new ItemStack(Items.EMERALD, 65)
        );
        assertTrue(reversal.isEmpty());
    }

    @Test
    void rejectsEmptyOrCostlessTrades() {
        assertTrue(TradeInversion.reverse(ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.EMERALD)).isEmpty());
        assertTrue(TradeInversion.reverse(new ItemStack(Items.CARROT), ItemStack.EMPTY, ItemStack.EMPTY).isEmpty());
    }

    @Test
    void paymentComparisonIsExactButAllowsExtraCount() {
        ItemStack plain = new ItemStack(Items.EMERALD, 3);
        ItemStack named = new ItemStack(Items.EMERALD, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("not the same"));

        assertTrue(ItemStackRules.containsPayment(new ItemStack(Items.EMERALD, 5), plain));
        assertFalse(ItemStackRules.containsPayment(new ItemStack(Items.EMERALD, 2), plain));
        assertFalse(ItemStackRules.containsPayment(named, plain));
        assertFalse(ItemStackRules.sameStack(new ItemStack(Items.EMERALD, 2), plain));
    }
}
