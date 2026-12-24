package dev.tradereversal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.MapCodec;
import dev.tradereversal.registry.ModRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Data-loading checks against NeoForge's ephemeral data-pack server. World-dependent
 * behavior lives in {@code TradeReversalGameTests}.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class ServerIntegrationTest {
    @Test
    void itemAndLootModifierTypeAreRegistered(MinecraftServer server) {
        assertNotNull(ModRegistries.TRADE_REVERSAL_BROOCH.get());
        assertFalse(new ItemStack(ModRegistries.TRADE_REVERSAL_BROOCH.get()).isEmpty());

        var serializerRegistry = server.registryAccess()
                .registryOrThrow(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS);
        MapCodec<? extends IGlobalLootModifier> codec = serializerRegistry.get(
                ResourceLocation.fromNamespaceAndPath(TradeReversalMod.MOD_ID, "add_item_with_chance"));
        assertNotNull(codec);
    }

    @Test
    void artifactsRecipeFollowsOptionalModPresence(MinecraftServer server) {
        var recipeId = ResourceLocation.fromNamespaceAndPath(TradeReversalMod.MOD_ID, "trade_reversal_brooch");
        if (ModList.get().isLoaded("artifacts")) {
            // Development runs include Artifacts as a local (non-published) runtime mod.
            assertTrue(server.getRecipeManager().byKey(recipeId).isPresent());
        } else {
            // Without Artifacts the NeoForge mod_loaded condition skips the recipe cleanly.
            assertTrue(server.getRecipeManager().byKey(recipeId).isEmpty());
        }
        assertNotNull(server.registryAccess().registryOrThrow(Registries.ITEM)
                .get(ResourceLocation.withDefaultNamespace("leather")));
    }
}
