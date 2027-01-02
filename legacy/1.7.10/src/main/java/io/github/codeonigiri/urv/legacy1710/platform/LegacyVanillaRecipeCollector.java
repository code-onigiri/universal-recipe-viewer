package io.github.codeonigiri.urv.legacy1710.platform;

import cpw.mods.fml.relauncher.ReflectionHelper;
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
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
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
        for (Object candidate : CraftingManager.getInstance().getRecipeList()) {
            if (!(candidate instanceof IRecipe)) continue;
            try {
                RecipeRecord record = crafting((IRecipe) candidate);
                if (record != null) records.add(record);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not collect legacy crafting recipe {}", candidate.getClass().getName(), error);
            }
        }
        for (Object candidate : FurnaceRecipes.smelting().getSmeltingList().entrySet()) {
            Map.Entry<?, ?> recipe = (Map.Entry<?, ?>) candidate;
            try {
                RecipeRecord record = smelting((ItemStack) recipe.getKey(), (ItemStack) recipe.getValue());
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
        List<?> recipeInputs;
        int columns;
        if (recipe instanceof ShapedRecipes) {
            ShapedRecipes shaped = (ShapedRecipes) recipe;
            recipeInputs = Arrays.asList(shaped.recipeItems);
            columns = shaped.recipeWidth;
        } else if (recipe instanceof ShapedOreRecipe) {
            recipeInputs = Arrays.asList(((ShapedOreRecipe) recipe).getInput());
            columns = ReflectionHelper.getPrivateValue(ShapedOreRecipe.class, (ShapedOreRecipe) recipe, "width");
        } else if (recipe instanceof ShapelessRecipes) {
            recipeInputs = ((ShapelessRecipes) recipe).recipeItems;
            columns = Math.min(3, recipeInputs.size());
        } else if (recipe instanceof ShapelessOreRecipe) {
            recipeInputs = ((ShapelessOreRecipe) recipe).getInput();
            columns = Math.min(3, recipeInputs.size());
        } else {
            return null;
        }
        columns = Math.max(1, columns);
        List<List<EntryKey>> slots = new ArrayList<>();
        List<IngredientNode> inputs = new ArrayList<>();
        boolean complete = true;
        for (Object ingredient : recipeInputs) {
            Set<EntryKey> alternatives = new LinkedHashSet<>();
            if (ingredient instanceof ItemStack) alternatives.addAll(inputKeys((ItemStack) ingredient));
            if (ingredient instanceof List) {
                for (Object value : (List<?>) ingredient) {
                    if (value instanceof ItemStack) alternatives.addAll(inputKeys((ItemStack) value));
                }
            }
            List<EntryKey> keys = new ArrayList<>(alternatives);
            slots.add(keys);
            if (!keys.isEmpty()) inputs.add(new SimpleIngredientNode(keys));
            else if (ingredient != null) complete = false;
        }
        int rows = Math.max(1, (slots.size() + columns - 1) / columns);
        List<EntryKey> outputs = Collections.singletonList(output);
        return new RecipeRecord(null, CRAFTING, inputs, outputs,
                Collections.singletonList(EntryKey.item("minecraft:crafting_table", 1)),
                RecipeRecord.Source.NATIVE, LegacyRecipeLayouts.grid(slots, columns, rows, outputs, 0),
                null, 0, 0, null, complete && !inputs.isEmpty());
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
        if (stack.getItemDamage() != OreDictionary.WILDCARD_VALUE) return Collections.singletonList(key);
        Set<EntryKey> variants = new LinkedHashSet<>();
        List<ItemStack> subItems = new ArrayList<>();
        stack.getItem().getSubItems(stack.getItem(), CreativeTabs.tabAllSearch, subItems);
        if (subItems.isEmpty()) subItems.add(new ItemStack(stack.getItem()));
        for (ItemStack variant : subItems) {
            if (variant == null) continue;
            ItemStack resolved = variant.copy();
            resolved.stackSize = stack.stackSize;
            if (stack.hasTagCompound()) resolved.setTagCompound(stack.getTagCompound());
            EntryKey entry = LegacyEntryKeys.fromItem(resolved);
            if (entry != null) variants.add(entry);
        }
        return new ArrayList<>(variants);
    }
}
