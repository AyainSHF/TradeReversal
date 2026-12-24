package dev.tradereversal;

import com.mojang.logging.LogUtils;
import dev.tradereversal.registry.ModRegistries;
import dev.tradereversal.trade.TradeRuntimeEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/**
 * Entry point for the Trade Reversal Brooch mod.
 */
@Mod(TradeReversalMod.MOD_ID)
public final class TradeReversalMod {
    public static final String MOD_ID = "tradereversal";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TradeReversalMod(IEventBus modEventBus) {
        ModRegistries.register(modEventBus);
        modEventBus.addListener(this::addCreativeTabEntries);
        NeoForge.EVENT_BUS.addListener(TradeRuntimeEvents::onServerTick);
    }

    private void addCreativeTabEntries(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModRegistries.TRADE_REVERSAL_BROOCH);
        }
    }
}
