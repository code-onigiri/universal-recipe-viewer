package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

final class ExportedRecipes {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExportedRecipes.class);

    private ExportedRecipes() {
    }

    static List<Category> categories(PluginData data) {
        Map<String, CategoryDefinition> definitions = new LinkedHashMap<>();
        Map<String, List<RecipeRecord>> recipes = new LinkedHashMap<>();
        for (var definition : data.getCategories()) {
            definitions.putIfAbsent(CategoryNormalizer.normalize(definition.getId()), definition);
        }
        for (var recipe : data.getRecipes()) {
            String id = CategoryNormalizer.normalize(recipe.getCategoryId());
            definitions.computeIfAbsent(id, missing -> CategoryDefinition.builder(missing).build());
            recipes.computeIfAbsent(id, missing -> new ArrayList<>()).add(recipe);
        }
        List<Category> categories = new ArrayList<>();
        definitions.forEach((id, definition) -> {
            ResourceLocation location = categoryId(id);
            if (location == null) {
                LOGGER.warn("Could not export invalid URV category ID {}", id);
                return;
            }
            List<RecipeRecord> records = recipes.getOrDefault(id, List.of());
            var catalysts = new LinkedHashSet<>(definition.getCatalysts());
            int width = definition.getWidth();
            int height = definition.getHeight();
            for (RecipeRecord recipe : records) {
                catalysts.addAll(recipe.getCatalysts());
                DeclarativeWidgetTree layout = layout(recipe);
                width = Math.max(width, layout.getWidth());
                height = Math.max(height, layout.getHeight());
            }
            categories.add(new Category(location, definition, List.copyOf(records), List.copyOf(catalysts), width, height));
        });
        return categories;
    }

    private static ResourceLocation categoryId(String id) {
        if (id.isBlank()) return null;
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location != null && location.getNamespace().equals("minecraft")) {
            return ResourceLocation.tryParse("universal_recipe_viewer:exported/" + location.getPath());
        }
        return location;
    }

    static DeclarativeWidgetTree layout(RecipeRecord recipe) {
        if (recipe.getLayout() instanceof DeclarativeWidgetTree tree) return tree;
        var builder = RecipeBuilder.builder(recipe.getRecipeId(), recipe.getCategoryId())
                .durationTicks(recipe.getDurationTicks());
        recipe.getInputs().forEach(builder::input);
        recipe.getOutputs().forEach(builder::output);
        recipe.getCatalysts().forEach(builder::catalyst);
        return (DeclarativeWidgetTree) builder.build().getLayout();
    }

    static ResourceLocation recipeId(RecipeRecord recipe) {
        String id = recipe.getRecipeId();
        return id == null || id.isBlank() ? null : ResourceLocation.tryParse(id);
    }

    static ItemStack item(EntryKey entry) {
        return entry == null ? ItemStack.EMPTY : PlatformStackHandle.fromEntryKey(entry, Minecraft.getInstance());
    }

    static Fluid fluid(EntryKey entry) {
        if (entry == null || entry.getType() != EntryKey.Type.FLUID || FluidAmounts.toNative(entry) == 0) return null;
        ResourceLocation id = ResourceLocation.tryParse(entry.getId());
        return id != null && BuiltInRegistries.FLUID.containsKey(id) ? BuiltInRegistries.FLUID.get(id) : null;
    }

    record Category(ResourceLocation id, CategoryDefinition definition, List<RecipeRecord> recipes,
                    List<EntryKey> catalysts, int width, int height) {
    }
}
