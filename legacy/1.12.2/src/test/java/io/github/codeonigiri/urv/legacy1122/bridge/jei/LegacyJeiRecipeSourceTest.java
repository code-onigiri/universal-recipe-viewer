package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.VanillaRecipeCategoryUid;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyJeiRecipeSourceTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void importsItemAndFluidSlotsAndIsolatesBrokenWrappers() {
        IRecipeCategory<?> category = proxy(IRecipeCategory.class, (instance, method, arguments) -> {
            if (method.getName().equals("getUid")) return VanillaRecipeCategoryUid.SMELTING;
            throw new UnsupportedOperationException(method.getName());
        });
        IRecipeWrapper valid = ingredients -> {
            ingredients.setInput(VanillaTypes.ITEM, new ItemStack(Items.STICK));
            ingredients.setInput(VanillaTypes.FLUID, new FluidStack(FluidRegistry.WATER, 250));
            ingredients.setOutput(VanillaTypes.ITEM, new ItemStack(Items.COAL));
        };
        IRecipeWrapper broken = ingredients -> { throw new LinkageError("broken plugin"); };
        IRecipeWrapper empty = ingredients -> {};
        IRecipeRegistry registry = proxy(IRecipeRegistry.class, (instance, method, arguments) -> {
            switch (method.getName()) {
                case "getRecipeCategories": return Collections.singletonList(category);
                case "getRecipeCatalysts": return Collections.emptyList();
                case "getRecipeWrappers": return Arrays.asList(broken, empty, valid);
                default: throw new UnsupportedOperationException(method.getName());
            }
        });
        LegacyJeiRecipeSource source = new LegacyJeiRecipeSource(registry, LegacyJeiRecipeSourceTest::ingredients);
        List<RecipeRecord> records = source.getRecipes();
        assertEquals(1, records.size());
        RecipeRecord imported = records.get(0);
        assertEquals("minecraft:smelting", imported.getCategoryId());
        assertEquals(Arrays.asList(EntryKey.item("minecraft:stick", 1), EntryKey.fluid("water", 250)),
                Arrays.asList(imported.getInputs().get(0).getAlternatives().get(0),
                        imported.getInputs().get(1).getAlternatives().get(0)));
        assertSame(valid, source.transferRecipe(imported.getTransferKey()).wrapper);
    }

    @Test
    void importsInputOnlyFuelAndSkipsEmptySlots() {
        IRecipeCategory<?> category = proxy(IRecipeCategory.class, (instance, method, arguments) -> {
            if (method.getName().equals("getUid")) return VanillaRecipeCategoryUid.FUEL;
            throw new UnsupportedOperationException(method.getName());
        });
        IRecipeWrapper fuel = ingredients -> ingredients.setInput(VanillaTypes.ITEM, new ItemStack(Items.COAL));
        IRecipeWrapper empty = ingredients -> ingredients.setInput(VanillaTypes.ITEM, ItemStack.EMPTY);
        IRecipeRegistry registry = proxy(IRecipeRegistry.class, (instance, method, arguments) -> {
            switch (method.getName()) {
                case "getRecipeCategories": return Collections.singletonList(category);
                case "getRecipeCatalysts": return Collections.emptyList();
                case "getRecipeWrappers": return Arrays.asList(empty, fuel);
                default: throw new UnsupportedOperationException(method.getName());
            }
        });
        LegacyJeiRecipeSource source = new LegacyJeiRecipeSource(registry, LegacyJeiRecipeSourceTest::ingredients);
        List<RecipeRecord> records = source.getRecipes();
        assertEquals(1, records.size());
        RecipeRecord imported = records.get(0);
        assertEquals("minecraft:fuel", imported.getCategoryId());
        assertEquals(Collections.singletonList(EntryKey.item("minecraft:coal", 1)),
                imported.getInputs().get(0).getAlternatives());
        assertTrue(imported.getOutputs().isEmpty());
    }

    @Test
    void deduplicatesLegacySmeltingCategoriesWithNativeRecipes() {
        EntryKey input = EntryKey.item("minecraft:iron_ore", 1);
        EntryKey output = EntryKey.item("minecraft:iron_ingot", 1);
        RecipeRecord vanilla = new RecipeRecord(null, "minecraft:smelting",
                Collections.singletonList(SimpleIngredientNode.of(input)), Collections.singletonList(output),
                Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
        RecipeRecord imported = new RecipeRecord(null, LegacyJeiRecipeSource.categoryId(VanillaRecipeCategoryUid.SMELTING),
                vanilla.getInputs(), vanilla.getOutputs(), Collections.emptyList(), RecipeRecord.Source.JEI, null, null);
        List<RecipeRecord> records = new RecipeDeduplicator().deduplicate(Arrays.asList(vanilla, imported));
        assertEquals(1, records.size());
        assertEquals(RecipeRecord.Source.NATIVE, records.get(0).getSource());
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static IIngredients ingredients() {
        Map<Object, List<?>> inputs = new HashMap<>();
        Map<Object, List<?>> outputs = new HashMap<>();
        return proxy(IIngredients.class, (instance, method, arguments) -> {
            switch (method.getName()) {
                case "setInput":
                    inputs.put(arguments[0], Collections.singletonList(Collections.singletonList(arguments[1])));
                    return null;
                case "setOutput":
                    outputs.put(arguments[0], Collections.singletonList(Collections.singletonList(arguments[1])));
                    return null;
                case "getInputs": return inputs.getOrDefault(arguments[0], Collections.emptyList());
                case "getOutputs": return outputs.getOrDefault(arguments[0], Collections.emptyList());
                default: throw new UnsupportedOperationException(method.getName());
            }
        });
    }
}
