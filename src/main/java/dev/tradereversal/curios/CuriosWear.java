package dev.tradereversal.curios;

import dev.tradereversal.registry.ModRegistries;
import net.minecraft.world.entity.LivingEntity;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Queries Curios' public API without relying on slot indices or private internals.
 */
public final class CuriosWear {
    public static final String BODY_SLOT = "body";

    private CuriosWear() {
    }

    public static boolean isWearingBrooch(LivingEntity entity) {
        if (entity == null) {
            return false;
        }

        var brooch = ModRegistries.TRADE_REVERSAL_BROOCH.get();
        return CuriosApi.getCuriosInventory(entity)
                .map(handler -> handler.findCurios(stack -> stack.is(brooch)).stream()
                        .anyMatch(result -> BODY_SLOT.equals(result.slotContext().identifier())
                                && !result.slotContext().cosmetic()))
                .orElse(false);
    }
}
