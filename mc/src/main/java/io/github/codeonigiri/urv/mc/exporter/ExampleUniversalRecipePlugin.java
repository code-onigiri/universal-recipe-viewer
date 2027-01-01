package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.LayoutBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.EntryKey;

public final class ExampleUniversalRecipePlugin implements UniversalRecipePlugin {
    private static final String CATEGORY = "urv_example:alloy_smelting";
    private static final EntryKey FURNACE = EntryKey.item("minecraft:blast_furnace", 1);

    @Override
    public String getPluginId() {
        return "urv_example";
    }

    @Override
    public void registerCategories(CategoryRegistrar registrar) {
        registrar.register(CategoryDefinition.builder(CATEGORY).title("Alloy Smelting").icon(FURNACE)
                .size(112, 60).catalyst(FURNACE).build());
    }

    @Override
    public void registerRecipes(RecipeRegistrar registrar) {
        EntryKey iron = EntryKey.item("minecraft:iron_ingot", 1);
        EntryKey gold = EntryKey.item("minecraft:gold_ingot", 1);
        EntryKey diamond = EntryKey.item("minecraft:diamond", 1);
        registrar.register(RecipeBuilder.builder("urv_example:alloy_diamond", CATEGORY)
                .input(iron).input(gold).output(diamond).catalyst(FURNACE)
                .durationTicks(200).energyCost(1600).energyUnit("FE")
                .layout(new LayoutBuilder(112, 60)
                        .label(3, 3, "10 s / 1600 FE")
                        .slot(3, 20, Role.INPUT, iron)
                        .slot(23, 20, Role.INPUT, gold)
                        .arrow(47, 21, 200)
                        .slot(75, 20, Role.OUTPUT, diamond)
                        .slot(3, 40, Role.CATALYST, FURNACE))
                .build());
    }
}
