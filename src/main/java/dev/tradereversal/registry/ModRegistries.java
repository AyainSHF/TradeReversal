package dev.tradereversal.registry;

import com.mojang.serialization.MapCodec;
import dev.tradereversal.TradeReversalMod;
import dev.tradereversal.item.TradeReversalBroochItem;
import dev.tradereversal.loot.AddItemWithChanceLootModifier;
import dev.tradereversal.trade.PendingPayout;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Common registries used by the mod.
 */
public final class ModRegistries {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TradeReversalMod.MOD_ID);

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIER_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, TradeReversalMod.MOD_ID);

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TradeReversalMod.MOD_ID);

    public static final DeferredItem<TradeReversalBroochItem> TRADE_REVERSAL_BROOCH = ITEMS.register(
            "trade_reversal_brooch",
            () -> new TradeReversalBroochItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<AddItemWithChanceLootModifier>>
            ADD_ITEM_WITH_CHANCE = LOOT_MODIFIER_TYPES.register(
                    "add_item_with_chance", () -> AddItemWithChanceLootModifier.CODEC
            );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PendingPayout>> PENDING_PAYOUT =
            ATTACHMENT_TYPES.register("pending_payout", () -> AttachmentType.builder(() -> PendingPayout.EMPTY)
                    .serialize(PendingPayout.CODEC, payout -> !payout.isEmpty())
                    .copyOnDeath()
                    .build());

    private ModRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        LOOT_MODIFIER_TYPES.register(modEventBus);
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
