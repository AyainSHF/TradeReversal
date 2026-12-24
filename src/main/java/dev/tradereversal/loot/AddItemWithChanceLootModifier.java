package dev.tradereversal.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Adds one configured stack with an independent probability. Existing loot is left untouched.
 */
public final class AddItemWithChanceLootModifier extends LootModifier {
    public static final MapCodec<AddItemWithChanceLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            codecStart(instance)
                    .and(instance.group(
                            ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(modifier -> modifier.item),
                            Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(modifier -> modifier.chance)
                    ))
                    .apply(instance, AddItemWithChanceLootModifier::new));

    private final ItemStack item;
    private final float chance;

    public AddItemWithChanceLootModifier(LootItemCondition[] conditions, ItemStack item, float chance) {
        super(conditions);
        this.item = item.copy();
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (context.getRandom().nextFloat() < this.chance) {
            generatedLoot.add(this.item.copy());
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
