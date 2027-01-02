package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class RecipeBuilder {
    private static final int SLOT_SPACING = 20;
    private static final int GRID_COLUMNS = 3;

    private final String recipeId;
    private final String categoryId;
    private final List<IngredientNode> inputs = new ArrayList<>();
    private final List<EntryKey> outputs = new ArrayList<>();
    private final List<EntryKey> catalysts = new ArrayList<>();
    private int durationTicks;
    private long energyCost;
    private String energyUnit;
    private String transferKey;
    private DeclarativeWidgetTree layout;

    public RecipeBuilder(String recipeId, String categoryId) {
        this.recipeId = recipeId;
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
    }

    public static RecipeBuilder builder(String recipeId, String categoryId) {
        return new RecipeBuilder(recipeId, categoryId);
    }

    public RecipeBuilder input(EntryKey... alternatives) {
        return input(Arrays.asList(alternatives));
    }

    public RecipeBuilder input(IngredientNode input) {
        return input(input.getAlternatives());
    }

    public RecipeBuilder input(List<EntryKey> alternatives) {
        for (EntryKey entry : alternatives) Objects.requireNonNull(entry, "alternative");
        inputs.add(new SimpleIngredientNode(alternatives));
        return this;
    }

    public RecipeBuilder output(EntryKey output) {
        return output(output, output.getChance());
    }

    public RecipeBuilder output(EntryKey output, double chance) {
        if (!(chance >= 0 && chance <= 1)) throw new IllegalArgumentException("Chance must be between zero and one");
        outputs.add(output.withChance(chance));
        return this;
    }

    public RecipeBuilder fluidInput(String id, long amount) { return input(EntryKey.fluid(id, amount)); }
    public RecipeBuilder fluidOutput(String id, long amount) { return output(EntryKey.fluid(id, amount)); }
    public RecipeBuilder chemicalInput(String id, long amount) { return input(EntryKey.chemical(id, amount)); }
    public RecipeBuilder chemicalOutput(String id, long amount) { return output(EntryKey.chemical(id, amount)); }
    public RecipeBuilder gasInput(String id, long amount) { return input(EntryKey.gas(id, amount)); }
    public RecipeBuilder gasOutput(String id, long amount) { return output(EntryKey.gas(id, amount)); }
    public RecipeBuilder energyInput(String id, long amount) { return input(EntryKey.energy(id, amount)); }
    public RecipeBuilder energyOutput(String id, long amount) { return output(EntryKey.energy(id, amount)); }

    public RecipeBuilder customInput(EntryDomain domain, String id, long amount, String unit) {
        return input(EntryKey.custom(domain, id, amount, unit));
    }

    public RecipeBuilder customOutput(EntryDomain domain, String id, long amount, String unit) {
        return output(EntryKey.custom(domain, id, amount, unit));
    }

    public RecipeBuilder catalyst(EntryKey catalyst) {
        catalysts.add(Objects.requireNonNull(catalyst, "catalyst"));
        return this;
    }

    public RecipeBuilder durationTicks(int durationTicks) {
        if (durationTicks < 0) throw new IllegalArgumentException("Duration cannot be negative");
        this.durationTicks = durationTicks;
        return this;
    }

    public RecipeBuilder energyCost(long energyCost) {
        if (energyCost < 0) throw new IllegalArgumentException("Energy cost cannot be negative");
        this.energyCost = energyCost;
        return this;
    }

    public RecipeBuilder energyUnit(String energyUnit) {
        this.energyUnit = Objects.requireNonNull(energyUnit, "energyUnit");
        return this;
    }

    public RecipeBuilder transferKey(String transferKey) {
        this.transferKey = transferKey;
        return this;
    }

    public RecipeBuilder layout(LayoutBuilder layout) {
        this.layout = layout.build();
        return this;
    }

    public RecipeRecord build() {
        return new RecipeRecord(recipeId, categoryId, inputs, outputs, catalysts, RecipeRecord.Source.NATIVE,
                layout == null ? defaultLayout() : layout, transferKey, durationTicks, energyCost, energyUnit);
    }

    private DeclarativeWidgetTree defaultLayout() {
        int inputColumns = Math.min(GRID_COLUMNS, Math.max(1, inputs.size()));
        int outputColumns = Math.min(GRID_COLUMNS, Math.max(1, outputs.size()));
        int mainRows = Math.max(1, Math.max(rows(inputs.size(), inputColumns), rows(outputs.size(), outputColumns)));
        int arrowX = 5 + inputColumns * SLOT_SPACING;
        int outputX = arrowX + 27;
        int catalystY = 2 + mainRows * SLOT_SPACING;
        LayoutBuilder builder = new LayoutBuilder(outputX + outputColumns * SLOT_SPACING,
                catalystY + rows(catalysts.size(), GRID_COLUMNS) * SLOT_SPACING);
        for (int i = 0; i < inputs.size(); i++) {
            builder.slot(2 + (i % inputColumns) * SLOT_SPACING, 2 + (i / inputColumns) * SLOT_SPACING,
                    Role.INPUT, inputs.get(i).getAlternatives());
        }
        if (!inputs.isEmpty() && !outputs.isEmpty()) {
            builder.arrow(arrowX, 3 + (mainRows - 1) * SLOT_SPACING / 2, durationTicks);
        }
        for (int i = 0; i < outputs.size(); i++) {
            builder.slot(outputX + (i % outputColumns) * SLOT_SPACING, 2 + (i / outputColumns) * SLOT_SPACING,
                    Role.OUTPUT, outputs.get(i));
        }
        for (int i = 0; i < catalysts.size(); i++) {
            builder.slot(2 + (i % GRID_COLUMNS) * SLOT_SPACING, catalystY + (i / GRID_COLUMNS) * SLOT_SPACING,
                    Role.CATALYST, catalysts.get(i));
        }
        return builder.build();
    }

    private static int rows(int count, int columns) {
        return (count + columns - 1) / columns;
    }
}
