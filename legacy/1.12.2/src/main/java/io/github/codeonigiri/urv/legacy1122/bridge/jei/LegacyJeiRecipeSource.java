package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.dedup.SandboxedRecipeSource;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyEntryKeys;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyRecipeLayouts;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyVanillaRecipeCollector;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.gui.IGuiIngredient;
import mezz.jei.api.gui.IGuiIngredientGroup;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.VanillaRecipeCategoryUid;
import mezz.jei.api.recipe.wrapper.ICraftingRecipeWrapper;
import mezz.jei.api.recipe.wrapper.IShapedCraftingRecipeWrapper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public final class LegacyJeiRecipeSource implements RecipeSourceSpi {
    private static final Logger LOGGER = LogManager.getLogger(LegacyJeiRecipeSource.class);
    private static final AtomicLong NEXT_TRANSFER = new AtomicLong();
    private final IRecipeRegistry registry;
    private final Supplier<IIngredients> ingredientsFactory;
    private final Map<String, TransferRecipe<?>> transfers = new LinkedHashMap<>();

    LegacyJeiRecipeSource(IRecipeRegistry registry) {
        this(registry, findIngredientsFactory());
    }

    LegacyJeiRecipeSource(IRecipeRegistry registry, Supplier<IIngredients> ingredientsFactory) {
        this.registry = registry;
        this.ingredientsFactory = ingredientsFactory;
    }

    @Override
    public List<RecipeRecord> getRecipes() {
        transfers.clear();
        return sandbox("registry", () -> {
            List<RecipeRecord> recipes = new ArrayList<>();
            for (IRecipeCategory<?> category : registry.getRecipeCategories()) {
                if (category == null) continue;
                recipes.addAll(sandbox("category " + category.getClass().getName(),
                        () -> collectCategory(category)));
            }
            return recipes;
        });
    }

    TransferRecipe<?> transferRecipe(String key) {
        return transfers.get(key);
    }

    private <T extends IRecipeWrapper> List<RecipeRecord> collectCategory(IRecipeCategory<T> category) {
        List<EntryKey> catalysts = new ArrayList<>();
        for (Object catalyst : registry.getRecipeCatalysts(category)) {
            EntryKey entry = LegacyEntryKeys.fromIngredient(catalyst);
            if (entry != null) catalysts.add(entry);
        }
        String uid = category.getUid();
        List<RecipeRecord> records = new ArrayList<>();
        for (T wrapper : registry.getRecipeWrappers(category)) {
            if (wrapper == null) continue;
            records.addAll(sandbox(uid + " / " + wrapper.getClass().getName(), () -> {
                RecipeRecord record = collectRecipe(category, uid, wrapper, catalysts);
                return record == null ? Collections.emptyList() : Collections.singletonList(record);
            }));
        }
        return records;
    }

    private <T extends IRecipeWrapper> RecipeRecord collectRecipe(IRecipeCategory<T> category, String uid,
                                                                   T wrapper, List<EntryKey> catalysts) {
        String categoryId = categoryId(uid);
        int duration = LegacyVanillaRecipeCollector.SMELTING.equals(categoryId) ? 200 : 0;
        List<List<EntryKey>> slots = new ArrayList<>();
        List<EntryKey> outputs = new ArrayList<>();
        if (ingredientsFactory != null) {
            IIngredients ingredients = ingredientsFactory.get();
            wrapper.getIngredients(ingredients);
            for (List<ItemStack> slot : ingredients.getInputs(VanillaTypes.ITEM)) slots.add(keys(slot, true));
            for (List<?> slot : ingredients.getInputs(VanillaTypes.FLUID)) slots.add(keys(slot, true));
            for (List<?> slot : ingredients.getOutputs(VanillaTypes.ITEM)) outputs.addAll(keys(slot, false));
            for (List<?> slot : ingredients.getOutputs(VanillaTypes.FLUID)) outputs.addAll(keys(slot, false));
        }
        if (outputs.isEmpty() && ingredientsFactory == null) {
            IRecipeLayoutDrawable drawable = registry.createRecipeLayoutDrawable(category, wrapper,
                    registry.createFocus(IFocus.Mode.OUTPUT, new ItemStack(Items.STICK)));
            if (drawable != null) {
                slots.clear();
                collectSlots(drawable.getItemStacks(), slots, outputs);
                collectSlots(drawable.getFluidStacks(), slots, outputs);
            }
        }
        boolean complete = true;
        List<IngredientNode> inputs = new ArrayList<>();
        for (List<EntryKey> slot : slots) {
            if (!slot.isEmpty()) inputs.add(new SimpleIngredientNode(slot));
            else if (!(wrapper instanceof IShapedCraftingRecipeWrapper)) complete = false;
        }
        if (outputs.isEmpty() && inputs.isEmpty()) return null;

        int columns = Math.max(1, Math.min(3, slots.size()));
        int rows = Math.max(1, (slots.size() + columns - 1) / columns);
        if (wrapper instanceof IShapedCraftingRecipeWrapper) {
            IShapedCraftingRecipeWrapper shaped = (IShapedCraftingRecipeWrapper) wrapper;
            if (shaped.getWidth() > 0 && shaped.getHeight() > 0) {
                columns = shaped.getWidth();
                rows = Math.max(shaped.getHeight(), (slots.size() + columns - 1) / columns);
            }
        }
        ResourceLocation id = wrapper instanceof ICraftingRecipeWrapper
                ? ((ICraftingRecipeWrapper) wrapper).getRegistryName() : null;
        String key = "jei:" + NEXT_TRANSFER.getAndIncrement();
        RecipeRecord record = new RecipeRecord(id == null ? null : id.toString(), categoryId, inputs,
                new ArrayList<>(new LinkedHashSet<>(outputs)), catalysts, RecipeRecord.Source.JEI,
                LegacyRecipeLayouts.grid(slots, columns, rows, outputs, duration), key, duration, 0, null,
                complete && !inputs.isEmpty() && !categoryId.equals("minecraft:fuel")
                        && !categoryId.equals("minecraft:information"));
        transfers.put(key, new TransferRecipe<>(category, wrapper));
        return record;
    }

    private static <T> void collectSlots(IGuiIngredientGroup<T> group, List<List<EntryKey>> slots,
                                         List<EntryKey> outputs) {
        for (IGuiIngredient<T> ingredient : new TreeMap<>(group.getGuiIngredients()).values()) {
            List<EntryKey> keys = keys(ingredient.getAllIngredients(), ingredient.isInput());
            if (ingredient.isInput()) slots.add(keys);
            else outputs.addAll(keys);
        }
    }

    private static List<EntryKey> keys(List<?> stacks, boolean input) {
        Set<EntryKey> keys = new LinkedHashSet<>();
        for (Object stack : stacks) {
            if (input && stack instanceof ItemStack) {
                keys.addAll(LegacyVanillaRecipeCollector.inputKeys((ItemStack) stack));
            } else {
                EntryKey key = LegacyEntryKeys.fromIngredient(stack);
                if (key != null) keys.add(key);
            }
        }
        return new ArrayList<>(keys);
    }

    static String categoryId(String uid) {
        switch (uid) {
            case VanillaRecipeCategoryUid.CRAFTING: return LegacyVanillaRecipeCollector.CRAFTING;
            case VanillaRecipeCategoryUid.SMELTING: return LegacyVanillaRecipeCollector.SMELTING;
            case VanillaRecipeCategoryUid.FUEL: return "minecraft:fuel";
            case VanillaRecipeCategoryUid.BREWING: return "minecraft:brewing";
            case VanillaRecipeCategoryUid.ANVIL: return "minecraft:anvil";
            case VanillaRecipeCategoryUid.INFORMATION:
            case VanillaRecipeCategoryUid.DESCRIPTION: return "minecraft:information";
            default: return uid;
        }
    }

    private static Supplier<IIngredients> findIngredientsFactory() {
        try {
            Constructor<? extends IIngredients> constructor =
                    Class.forName("mezz.jei.ingredients.Ingredients").asSubclass(IIngredients.class).getConstructor();
            return () -> newIngredients(constructor);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException | SecurityException unavailable) {
            return null;
        }
    }

    private static IIngredients newIngredients(Constructor<? extends IIngredients> constructor) {
        try {
            return constructor.newInstance();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not create JEI ingredients", error);
        }
    }

    private static List<RecipeRecord> sandbox(String context, RecipeSourceSpi source) {
        SandboxedRecipeSource sandbox = new SandboxedRecipeSource("JEI/HEI", context, source);
        List<RecipeRecord> records = sandbox.getRecipes();
        for (SandboxFailure failure : sandbox.getFailures()) {
            LOGGER.warn("Could not import JEI/HEI {}", context, failure.getException());
        }
        return records;
    }

    static final class TransferRecipe<T extends IRecipeWrapper> {
        final IRecipeCategory<T> category;
        final T wrapper;

        TransferRecipe(IRecipeCategory<T> category, T wrapper) {
            this.category = category;
            this.wrapper = wrapper;
        }

        IRecipeLayoutDrawable layout(IRecipeRegistry registry, List<EntryKey> outputs) {
            for (EntryKey output : outputs) {
                Object ingredient = LegacyEntryKeys.toFluid(output);
                if (ingredient == null) {
                    ItemStack stack = LegacyEntryKeys.toItem(output);
                    if (stack.isEmpty()) continue;
                    ingredient = stack;
                }
                return registry.createRecipeLayoutDrawable(category, wrapper,
                        registry.createFocus(IFocus.Mode.OUTPUT, ingredient));
            }
            return null;
        }
    }
}
