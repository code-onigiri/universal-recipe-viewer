package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.bridge.BridgeIngredientDomains;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class JeiIngredients {
    private final IJeiRuntime runtime;
    private final Minecraft minecraft = Minecraft.getInstance();
    private final Map<EntryKey, ITypedIngredient<?>> indexedIngredients = new HashMap<>();
    private final Map<EntryKey, ITypedIngredient<?>> recipeIngredients = new HashMap<>();

    JeiIngredients(IJeiRuntime runtime) {
        this.runtime = runtime;
    }

    void clearRecipeIngredients() { recipeIngredients.clear(); }

    EntryKey recipeKey(ITypedIngredient<?> typed) {
        EntryKey key = key(typed);
        if (key.getType() != EntryKey.Type.ITEM) recipeIngredients.putIfAbsent(key.identityKey(), typed);
        return key;
    }

    //? if <1.21 {
    /*@SuppressWarnings("deprecation")
    *///?}
    <T> EntryKey key(ITypedIngredient<T> typed) {
        T value = typed.getIngredient();
        if (value instanceof ItemStack stack) return new PlatformStackHandle(stack).toEntryKey(minecraft);
        var helper = runtime.getIngredientManager().getIngredientHelper(typed.getType());
        String id = helper.getResourceLocation(value).toString();
        //? if >=1.21 {
        String uid = String.valueOf(helper.getUid(typed, UidContext.Recipe));
        //?} else {
        /*String uid = helper.getUniqueId(value, UidContext.Recipe);
        *///?}
        boolean fluid = typed.getType() == runtime.getJeiHelpers().getPlatformFluidHelper().getFluidIngredientType();
        String typeId = typed.getType().getUid();
        String metadata = JeiIngredientUid.metadata(typeId, id, uid, fluid);
        long amount = helper.getAmount(value);
        return fluid ? FluidAmounts.fromNative(id, metadata, amount, 1)
                : EntryKey.of(BridgeIngredientDomains.classify(typeId, id), id, metadata, amount, 1);
    }

    Optional<? extends ITypedIngredient<?>> find(EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) {
            ItemStack stack = PlatformStackHandle.fromEntryKey(key, minecraft);
            return stack.isEmpty() ? Optional.empty() : runtime.getIngredientManager().createTypedIngredient(stack);
        }
        EntryKey identity = key.identityKey();
        ITypedIngredient<?> typed = recipeIngredients.get(identity);
        return Optional.ofNullable(typed != null ? typed : indexedIngredients.get(identity));
    }

    List<IndexEntry> collect() {
        indexedIngredients.clear();
        List<IndexEntry> entries = new ArrayList<>();
        var manager = runtime.getIngredientManager();
        for (var type : manager.getRegisteredIngredientTypes()) {
            try {
                collectType(type, entries);
            } catch (Throwable error) {
                JeiRecipeSource.LOGGER.warn("Could not enumerate a JEI ingredient type", error);
            }
        }
        return entries;
    }

    private <T> void collectType(IIngredientType<T> type, List<IndexEntry> entries) {
        var manager = runtime.getIngredientManager();
        var helper = manager.getIngredientHelper(type);
        for (T ingredient : manager.getAllIngredients(type)) {
            try {
                var typed = manager.createTypedIngredient(type, ingredient).orElse(null);
                if (typed == null) continue;
                EntryKey key = key(typed);
                var aliases = manager.getIngredientAliases(typed);
                if (ingredient instanceof ItemStack stack) {
                    var handle = new PlatformStackHandle(stack);
                    entries.add(new IndexEntry(key, handle.displayName(), handle.modId(), handle.modName(),
                            handle.tags(), handle.tooltipLines(minecraft), aliases));
                } else {
                    String mod = helper.getDisplayModId(ingredient);
                    var tags = helper.getTagStream(ingredient).map(Object::toString).toList();
                    entries.add(new IndexEntry(key, helper.getDisplayName(ingredient), mod, mod, tags, List.of(), aliases));
                    indexedIngredients.putIfAbsent(key.identityKey(), typed);
                }
            } catch (Throwable error) {
                JeiRecipeSource.LOGGER.warn("Could not import a JEI ingredient", error);
            }
        }
    }
}
