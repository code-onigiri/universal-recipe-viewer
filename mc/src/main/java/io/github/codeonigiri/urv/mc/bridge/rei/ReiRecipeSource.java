package io.github.codeonigiri.urv.mc.bridge.rei;

import io.github.codeonigiri.urv.dedup.SandboxedRecipeSource;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.mc.exporter.ExportedReiDisplay;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

final class ReiRecipeSource implements RecipeSourceSpi {
    static final Logger LOGGER = LoggerFactory.getLogger(ReiRecipeSource.class);

    private final ReiIngredients ingredients;

    ReiRecipeSource(ReiIngredients ingredients) {
        this.ingredients = ingredients;
    }

    @Override
    public Iterable<RecipeRecord> getRecipes() {
        ingredients.clearRecipeStacks();
        var registry = DisplayRegistry.getInstance();
        List<RecipeRecord> records = new ArrayList<>();
        registry.getAll().forEach((id, displays) -> {
            String categoryId = id.getIdentifier().toString();
            collect(categoryId, records, () -> {
                collectCategory(id, displays, records);
                return List.of();
            });
        });
        return records;
    }

    private <D extends Display> void collectCategory(CategoryIdentifier<D> id, List<Display> displays,
                                                     List<RecipeRecord> records) {
        var configuration = CategoryRegistry.getInstance().tryGet(id).orElse(null);
        if (configuration == null) return;
        var category = configuration.getCategory();
        String categoryId = id.getIdentifier().toString();
        String title = category.getTitle().getString();
        var stations = configuration.getWorkstations().stream()
                .flatMap(ingredient -> ingredients.keys(ingredient).stream()).distinct().toList();
        for (Display display : displays) {
            if (display instanceof ExportedReiDisplay) continue;
            collect(categoryId + " / " + display.getClass().getName(), records, () -> {
                // The display registry indexes each display by its own typed category identifier.
                @SuppressWarnings("unchecked") D typed = (D) display;
                String recipeId = display.getDisplayLocation().map(ResourceLocation::toString).orElse(null);
                List<IngredientNode> inputs = new ArrayList<>();
                for (var input : display.getInputEntries()) {
                    var keys = ingredients.keys(input);
                    if (!keys.isEmpty()) inputs.add(new SimpleIngredientNode(keys));
                }
                List<EntryKey> outputs = display.getOutputEntries().stream()
                        .flatMap(ingredient -> ingredients.keys(ingredient).stream()).toList();
                var layout = new ReiDelegateLayout<>(typed, category, ingredients, title);
                return List.of(new RecipeRecord(recipeId, categoryId, inputs, outputs, stations,
                        RecipeRecord.Source.REI, layout, recipeId));
            });
        }
    }

    private static void collect(String context, List<RecipeRecord> records,
                                Supplier<Iterable<RecipeRecord>> source) {
        var sandbox = new SandboxedRecipeSource("REI", context, source::get);
        records.addAll(sandbox.getRecipes());
        for (var failure : sandbox.getFailures()) {
            LOGGER.warn("Could not import {} display from {}", failure.getSourceName(), failure.getContext(),
                    failure.getException());
        }
    }
}
