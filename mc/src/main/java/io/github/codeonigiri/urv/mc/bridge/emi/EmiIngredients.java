package io.github.codeonigiri.urv.mc.bridge.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.bridge.BridgeIngredientDomains;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class EmiIngredients {
    private final Map<EntryKey, EmiStack> recipeStacks = new HashMap<>();
    private final Map<EntryKey, EmiStack> indexStacks = new HashMap<>();

    void clearRecipeStacks() { recipeStacks.clear(); }

    List<EntryKey> keys(EmiIngredient ingredient) {
        return ingredient.getEmiStacks().stream().filter(stack -> !stack.isEmpty())
                .map(stack -> {
                    EntryKey key = key(stack, ingredient.getAmount(), ingredient.getChance());
                    if (key.getType() != EntryKey.Type.ITEM) recipeStacks.putIfAbsent(key.identityKey(), stack);
                    return key;
                }).distinct().toList();
    }

    private EntryKey key(EmiStack stack, long amount, float nativeChance) {
        double chance = Double.parseDouble(Float.toString(nativeChance));
        var item = stack.getItemStack();
        if (!item.isEmpty()) {
            var identity = new PlatformStackHandle(item).toEntryKey(Minecraft.getInstance());
            return identity.withAmount(amount).withChance(chance);
        }
        //? if >=1.21 {
        var changes = stack.getComponentChanges();
        String metadata = changes == null || changes.isEmpty() ? null : changes.toString();
        //?} else {
        /*var tag = stack.getNbt();
        String metadata = tag == null || tag.isEmpty() ? null : new net.minecraft.nbt.StringTagVisitor().visit(tag);
        *///?}
        String id = stack.getId().toString();
        if (stack.getKey() instanceof Fluid) return FluidAmounts.fromNative(id, metadata, amount, chance);
        return EntryKey.of(BridgeIngredientDomains.classify(stack.getClass().getName(), id),
                id, metadata, amount, chance);
    }

    EmiStack find(EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) {
            return EmiStack.of(PlatformStackHandle.fromEntryKey(key, Minecraft.getInstance()), key.getAmount());
        }
        EmiStack stack = indexStacks.get(key.identityKey());
        if (stack == null) stack = recipeStacks.get(key.identityKey());
        if (stack == null) return EmiStack.EMPTY;
        long amount = stack.getKey() instanceof Fluid ? FluidAmounts.toNative(key) : key.getAmount();
        return amount <= 0 ? EmiStack.EMPTY : stack.copy().setAmount(amount);
    }

    List<IndexEntry> collect() {
        indexStacks.clear();
        List<IndexEntry> entries = new ArrayList<>();
        for (EmiStack stack : EmiApi.getIndexStacks()) {
            try {
                if (stack.isEmpty()) continue;
                EntryKey key = key(stack, stack.getAmount(), stack.getChance());
                String mod = stack.getId().getNamespace();
                entries.add(new IndexEntry(key, stack.getName().getString(), mod, mod, List.of(),
                        stack.getTooltipText().stream().map(Component::getString).toList()));
                indexStacks.putIfAbsent(key.identityKey(), stack);
            } catch (Throwable error) {
                EmiRecipeSource.LOGGER.warn("Could not import an EMI ingredient", error);
            }
        }
        return entries;
    }
}
