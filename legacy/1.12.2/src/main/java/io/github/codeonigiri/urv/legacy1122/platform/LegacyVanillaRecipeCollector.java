package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LegacyVanillaRecipeCollector implements RecipeSourceSpi {
    public static final String CRAFTING = "minecraft:crafting";
    public static final String SMELTING = "minecraft:smelting";
    private static final Logger LOGGER = LogManager.getLogger(LegacyVanillaRecipeCollector.class);
    private static final int SMELTING_TICKS = 200;

    @Override
    public List<RecipeRecord> getRecipes() {
        List<RecipeRecord> records = new ArrayList<>();
        for (IRecipe recipe : CraftingManager.REGISTRY) {
            try {
                RecipeRecord record = crafting(recipe);
                if (record != null) records.add(record);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not collect legacy crafting recipe {}", recipe.getClass().getName(), error);
            }
        }
        for (Map.Entry<ItemStack, ItemStack> recipe : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
            try {
                RecipeRecord record = smelting(recipe.getKey(), recipe.getValue());
                if (record != null) records.add(record);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not collect legacy smelting recipe", error);
            }
        }
        return records;
    }

    static RecipeRecord crafting(IRecipe recipe) {
        EntryKey output = LegacyEntryKeys.fromItem(recipe.getRecipeOutput());
        if (output == null) return null;

        List<List<EntryKey>> slots = new ArrayList<>();
        List<IngredientNode> inputs = new ArrayList<>();
        boolean complete = true;
        for (Ingredient ingredient : recipe.getIngredients()) {
            Set<EntryKey> alternatives = new LinkedHashSet<>();
            for (ItemStack stack : ingredient.getMatchingStacks()) {
                alternatives.addAll(inputKeys(stack));
            }
            List<EntryKey> keys = new ArrayList<>(alternatives);
            slots.add(keys);
            if (!keys.isEmpty()) inputs.add(new SimpleIngredientNode(keys));
            else if (ingredient != Ingredient.EMPTY) complete = false;
        }

        int columns = Math.max(1, Math.min(3, slots.size()));
        int rows = Math.max(1, (slots.size() + columns - 1) / columns);
        if (recipe instanceof IShapedRecipe) {
            IShapedRecipe shaped = (IShapedRecipe) recipe;
            if (shaped.getRecipeWidth() > 0 && shaped.getRecipeHeight() > 0) {
                columns = shaped.getRecipeWidth();
                rows = Math.max(shaped.getRecipeHeight(), (slots.size() + columns - 1) / columns);
            }
        }

        List<EntryKey> outputs = Collections.singletonList(output);
        return new RecipeRecord(recipe.getRegistryName() == null ? null : recipe.getRegistryName().toString(),
                CRAFTING, inputs, outputs, Collections.singletonList(EntryKey.item("minecraft:crafting_table", 1)),
                RecipeRecord.Source.NATIVE, LegacyRecipeLayouts.grid(slots, columns, rows, outputs, 0),
                null, 0, 0, null, complete && !inputs.isEmpty() && !recipe.isDynamic());
    }

    static RecipeRecord smelting(ItemStack input, ItemStack result) {
        List<EntryKey> keys = inputKeys(input);
        EntryKey output = LegacyEntryKeys.fromItem(result);
        if (keys.isEmpty() || output == null) return null;
        List<EntryKey> outputs = Collections.singletonList(output);
        return new RecipeRecord(null, SMELTING, Collections.singletonList(new SimpleIngredientNode(keys)),
                outputs, Collections.singletonList(EntryKey.item("minecraft:furnace", 1)),
                RecipeRecord.Source.NATIVE, LegacyRecipeLayouts.grid(Collections.singletonList(keys), 1, 1,
                outputs, SMELTING_TICKS), null, SMELTING_TICKS, 0, null);
    }

    public static List<EntryKey> inputKeys(ItemStack stack) {
        EntryKey key = LegacyEntryKeys.fromItem(stack);
        if (key == null) return Collections.emptyList();
        if (stack.getItemDamage() != OreDictionary.WILDCARD_VALUE) {
            return Collections.singletonList(key);
        }
        Set<EntryKey> variants = new LinkedHashSet<>();
        NonNullList<ItemStack> subItems = NonNullList.create();
        stack.getItem().getSubItems(CreativeTabs.SEARCH, subItems);
        if (subItems.isEmpty()) subItems.add(new ItemStack(stack.getItem(), stack.getCount()));
        for (ItemStack variant : subItems) {
            EntryKey entry = LegacyEntryKeys.fromItem(variant);
            if (entry != null) variants.add(entry.withAmount(key.getAmount()));
        }
        return new ArrayList<>(variants);
    }
}
