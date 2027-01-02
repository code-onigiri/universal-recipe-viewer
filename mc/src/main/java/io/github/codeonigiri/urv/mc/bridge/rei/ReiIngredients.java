package io.github.codeonigiri.urv.mc.bridge.rei;

import dev.architectury.fluid.FluidStack;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.bridge.BridgeIngredientDomains;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.TooltipContext;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.ComparisonContext;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import net.minecraft.world.item.Item;
//?}

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class ReiIngredients {
    private final Map<EntryKey, EntryStack<?>> recipeStacks = new HashMap<>();
    private final Map<EntryKey, EntryStack<?>> indexStacks = new HashMap<>();

    void clearRecipeStacks() { recipeStacks.clear(); }

    List<EntryKey> keys(EntryIngredient ingredient) {
        return ingredient.stream().map(this::key).filter(Objects::nonNull).distinct().toList();
    }

    EntryKey key(EntryStack<?> stack) {
        if (stack.isEmpty()) return null;
        if (stack.getValue() instanceof ItemStack item) {
            return new PlatformStackHandle(item).toEntryKey(Minecraft.getInstance());
        }
        EntryKey key = nonItemKey(stack);
        recipeStacks.putIfAbsent(key.identityKey(), stack);
        return key;
    }

    private static <T> EntryKey nonItemKey(EntryStack<T> stack) {
        T value = stack.getValue();
        var id = stack.getIdentifier();
        if (value instanceof FluidStack fluid && id != null) {
            //? if >=1.21 {
            var patch = fluid.getPatch();
            String metadata = patch == null || patch.isEmpty() ? null : patch.toString();
            //?} else {
            /*var tag = fluid.getTag();
            String metadata = tag == null || tag.isEmpty() ? null : new net.minecraft.nbt.StringTagVisitor().visit(tag);
            *///?}
            return FluidAmounts.fromNative(id.toString(), metadata, fluid.getAmount(), 1);
        }
        var normalized = stack.normalize();
        long hash = normalized.getDefinition().hash(normalized, normalized.getValue(), ComparisonContext.EXACT);
        String typeId = stack.getType().getId().toString();
        String entryId = id == null ? typeId : id.toString();
        return EntryKey.of(BridgeIngredientDomains.classify(typeId, entryId),
                entryId, Long.toUnsignedString(hash), 1, 1);
    }

    EntryStack<?> find(EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) {
            return EntryStacks.of(PlatformStackHandle.fromEntryKey(key, Minecraft.getInstance()));
        }
        EntryStack<?> stack = indexStacks.get(key.identityKey());
        if (stack == null) stack = recipeStacks.get(key.identityKey());
        if (stack == null) return EntryStack.empty();
        if (stack.getValue() instanceof FluidStack fluid) {
            long amount = FluidAmounts.toNative(key);
            return amount <= 0 ? EntryStack.empty() : EntryStacks.of(fluid.copyWithAmount(amount));
        }
        return stack;
    }

    static TooltipContext context(Point point) {
        //? if >=1.21 {
        return TooltipContext.of(point, Item.TooltipContext.of(Minecraft.getInstance().level));
        //?} else {
        /*return TooltipContext.of(point);
        *///?}
    }

    List<IndexEntry> collect() {
        indexStacks.clear();
        return EntryRegistry.getInstance().getEntryStacks().sequential().map(stack -> {
            try {
                if (stack.isEmpty()) return null;
                var context = context(new Point(0, 0));
                var tooltip = stack.getTooltip(context, false);
                List<String> lines = tooltip == null ? List.of() : tooltip.entries().stream()
                        .filter(Tooltip.Entry::isText).map(Tooltip.Entry::getAsText).map(Component::getString).toList();
                if (stack.getValue() instanceof ItemStack item) {
                    var handle = new PlatformStackHandle(item);
                    return new IndexEntry(handle.toEntryKey(Minecraft.getInstance()), handle.displayName(),
                            handle.modId(), handle.modName(), handle.tags(), lines);
                }
                EntryKey key = nonItemKey(stack);
                String mod = stack.getContainingNamespace();
                var entry = new IndexEntry(key, stack.asFormattedText(context).getString(), mod, mod, List.of(), lines);
                indexStacks.putIfAbsent(key.identityKey(), stack);
                return entry;
            } catch (Throwable error) {
                ReiRecipeSource.LOGGER.warn("Could not import a REI ingredient", error);
                return null;
            }
        }).filter(Objects::nonNull).toList();
    }
}
