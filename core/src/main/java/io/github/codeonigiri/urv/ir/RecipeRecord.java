package io.github.codeonigiri.urv.ir;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class RecipeRecord {
    public enum Source {
        NATIVE, EMI, JEI, REI, NEI
    }

    private final String recipeId;
    private final String categoryId;
    private final List<IngredientNode> inputs;
    private final List<EntryKey> outputs;
    private final List<EntryKey> catalysts;
    private final Source source;
    private final WidgetTree layout;
    private final String transferKey;
    private final int durationTicks;
    private final long energyCost;
    private final String energyUnit;
    private final boolean supportsCraftingTree;

    public RecipeRecord(String recipeId, String categoryId, List<IngredientNode> inputs,
                        List<EntryKey> outputs, List<EntryKey> catalysts, Source source,
                        WidgetTree layout, String transferKey) {
        this(recipeId, categoryId, inputs, outputs, catalysts, source, layout, transferKey, 0, 0, null);
    }

    public RecipeRecord(String recipeId, String categoryId, List<IngredientNode> inputs,
                        List<EntryKey> outputs, List<EntryKey> catalysts, Source source,
                        WidgetTree layout, String transferKey, int durationTicks, long energyCost, String energyUnit) {
        this(recipeId, categoryId, inputs, outputs, catalysts, source, layout, transferKey,
                durationTicks, energyCost, energyUnit, true);
    }

    public RecipeRecord(String recipeId, String categoryId, List<IngredientNode> inputs,
                        List<EntryKey> outputs, List<EntryKey> catalysts, Source source,
                        WidgetTree layout, String transferKey, int durationTicks, long energyCost, String energyUnit,
                        boolean supportsCraftingTree) {
        this.recipeId = recipeId;
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
        this.inputs = immutableCopy(inputs);
        this.outputs = immutableCopy(outputs);
        this.catalysts = immutableCopy(catalysts);
        this.source = Objects.requireNonNull(source, "source");
        this.layout = layout;
        this.transferKey = transferKey;
        this.durationTicks = durationTicks;
        this.energyCost = energyCost;
        this.energyUnit = energyUnit;
        this.supportsCraftingTree = supportsCraftingTree;
    }

    private static <T> List<T> immutableCopy(List<T> entries) {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    public String getRecipeId() {
        return recipeId;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public List<IngredientNode> getInputs() {
        return inputs;
    }

    public List<EntryKey> getOutputs() {
        return outputs;
    }

    public List<EntryKey> getCatalysts() {
        return catalysts;
    }

    public Source getSource() {
        return source;
    }

    public WidgetTree getLayout() {
        return layout;
    }

    public String getTransferKey() {
        return transferKey;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public long getEnergyCost() {
        return energyCost;
    }

    public String getEnergyUnit() {
        return energyUnit;
    }

    public boolean supportsCraftingTree() {
        return supportsCraftingTree;
    }
}
