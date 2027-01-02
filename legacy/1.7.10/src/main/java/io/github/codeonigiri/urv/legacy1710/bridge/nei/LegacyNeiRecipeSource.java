package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.ICraftingHandler;
import codechicken.nei.recipe.TemplateRecipeHandler;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyEntryKeys;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyRecipeLayouts;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyVanillaRecipeCollector;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class LegacyNeiRecipeSource implements RecipeSourceSpi {
    private static final Logger LOGGER = LogManager.getLogger(LegacyNeiRecipeSource.class);
    private final Map<String, TransferRecipe> transfers = new LinkedHashMap<>();

    @Override
    public List<RecipeRecord> getRecipes() {
        transfers.clear();
        List<RecipeRecord> records = new ArrayList<>();
        Set<ICraftingHandler> handlers = new LinkedHashSet<>(GuiCraftingRecipe.craftinghandlers);
        try {
            handlers.addAll(GuiCraftingRecipe.serialCraftingHandlers);
        } catch (NoSuchFieldError classicNei) {
            // Only GTNH NEI has a separate list for serial handlers.
        }
        for (ICraftingHandler handler : handlers) {
            try {
                String overlay = overlayId(handler);
                ICraftingHandler loaded = overlay == null || overlay.isEmpty() ? null : handler.getRecipeHandler(overlay);
                if (loaded == null || loaded.numRecipes() == 0) loaded = handler.getRecipeHandler("all");
                if (loaded == null) continue;
                String category = category(overlay, handler.getClass().getName());
                for (int i = 0, size = loaded.numRecipes(); i < size; i++) {
                    try {
                        collect(records, loaded, category, i);
                    } catch (RuntimeException | LinkageError error) {
                        LOGGER.debug("Could not read NEI recipe {} from {}", i, handler.getClass().getName(), error);
                    }
                }
            } catch (RuntimeException | LinkageError error) {
                LOGGER.debug("Could not enumerate NEI handler {}", handler.getClass().getName(), error);
            }
        }
        return records;
    }

    private static String overlayId(ICraftingHandler handler) {
        if (handler instanceof TemplateRecipeHandler) return ((TemplateRecipeHandler) handler).getOverlayIdentifier();
        try {
            return handler.getOverlayIdentifier();
        } catch (NoSuchMethodError classicNei) {
            return null;
        }
    }

    private void collect(List<RecipeRecord> records, ICraftingHandler handler, String category, int index) {
        PositionedStack result = handler.getResultStack(index);
        EntryKey output = result == null ? null : LegacyEntryKeys.fromItem(result.item);
        List<PositionedStack> ingredients = handler.getIngredientStacks(index);
        if (ingredients == null) return;
        List<PositionedStack> others = handler.getOtherStacks(index);
        List<EntryKey> additionalOutputs = new ArrayList<>();
        List<SlotWidget> additionalInputs = new ArrayList<>();
        if (others != null) {
            for (PositionedStack slot : others) {
                if (result == null) {
                    EntryKey key = slot == null ? null : LegacyEntryKeys.fromItem(slot.item);
                    if (key != null) additionalOutputs.add(key);
                } else if (slot != null) {
                    additionalInputs.add(inputSlot(slot));
                }
            }
        }
        List<SlotWidget> slots = new ArrayList<>();
        for (PositionedStack slot : ingredients) {
            if (slot != null) slots.add(inputSlot(slot));
        }
        String key = "nei:" + transfers.size();
        RecipeRecord record = record(category, slots, output, additionalInputs, additionalOutputs, key);
        if (record != null) {
            transfers.put(key, new TransferRecipe(handler, index));
            records.add(record);
        }
    }

    private static SlotWidget inputSlot(PositionedStack slot) {
        Set<EntryKey> variants = new LinkedHashSet<>();
        if (slot.items != null) {
            for (ItemStack stack : slot.items) variants.addAll(LegacyVanillaRecipeCollector.inputKeys(stack));
        }
        return new SlotWidget(slot.relx, slot.rely, SlotWidget.Role.INPUT, new ArrayList<>(variants));
    }

    static String category(String overlay, String handlerName) {
        if ("crafting".equals(overlay)) return LegacyVanillaRecipeCollector.CRAFTING;
        if ("smelting".equals(overlay)) return LegacyVanillaRecipeCollector.SMELTING;
        String name = overlay == null || overlay.isEmpty() ? handlerName : overlay;
        return "nei:" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._/-]+", "_");
    }

    static RecipeRecord record(String category, List<SlotWidget> ingredients, EntryKey output,
                               List<SlotWidget> additionalInputs, List<EntryKey> additionalOutputs,
                               String transferKey) {
        List<EntryKey> outputs = output == null ? additionalOutputs : Collections.singletonList(output);
        if (outputs.isEmpty()) return null;
        boolean smelting = LegacyVanillaRecipeCollector.SMELTING.equals(category);
        List<SlotWidget> slots = new ArrayList<>(ingredients);
        List<EntryKey> catalysts = new ArrayList<>();
        if (LegacyVanillaRecipeCollector.CRAFTING.equals(category)) {
            catalysts.add(EntryKey.item("minecraft:crafting_table", 1));
        } else if (smelting) {
            catalysts.add(EntryKey.item("minecraft:furnace", 1));
        }
        if (smelting) {
            for (SlotWidget fuel : additionalInputs) {
                catalysts.addAll(fuel.getAlternatives());
                slots.add(new SlotWidget(fuel.getX(), fuel.getY(), SlotWidget.Role.CATALYST, fuel.getAlternatives()));
            }
        } else {
            slots.addAll(additionalInputs);
        }
        List<IngredientNode> inputs = new ArrayList<>();
        for (SlotWidget slot : slots) {
            if (slot.getRole() == SlotWidget.Role.INPUT && !slot.getAlternatives().isEmpty()) {
                inputs.add(new SimpleIngredientNode(slot.getAlternatives()));
            }
        }
        int duration = smelting ? 200 : 0;
        return new RecipeRecord(null, category, inputs, outputs, catalysts, RecipeRecord.Source.NEI,
                LegacyRecipeLayouts.positioned(slots, outputs, duration), transferKey, duration, 0, null,
                !inputs.isEmpty() && inputs.size() == ingredients.size() + (smelting ? 0 : additionalInputs.size()));
    }

    TransferRecipe transferRecipe(String key) {
        return transfers.get(key);
    }

    static final class TransferRecipe {
        final ICraftingHandler handler;
        final int index;

        TransferRecipe(ICraftingHandler handler, int index) {
            this.handler = handler;
            this.index = index;
        }
    }
}
