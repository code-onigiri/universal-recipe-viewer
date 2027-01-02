package io.github.codeonigiri.urv.mc.ui.workspace;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.OutputChance;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;

final class RecipeDetails {
    static final int LINE = 12;

    private RecipeDetails() {}

    static List<List<Row>> sections(OverlayGraphics ui, RecipeRecord recipe) {
        String id = recipe.getRecipeId();
        var overview = List.of(new Row("Recipe", TEXT), new Row(id == null ? "Unnamed recipe" : id, TEXT),
                new Row("Category: " + recipe.getCategoryId(), TEXT), new Row("Source: " + recipe.getSource(), MUTED));
        var inputs = new ArrayList<Row>();
        for (var input : recipe.getInputs()) {
            var names = new ArrayList<String>();
            for (EntryKey key : input.getAlternatives()) names.add(entry(ui, key, key.getAmount()));
            inputs.add(new Row(names.isEmpty() ? "Any / unspecified" : String.join(" or ", names), TEXT));
        }
        var outputs = new ArrayList<Row>();
        for (EntryKey key : recipe.getOutputs()) {
            String chance = OutputChance.label(key, recipe.getOutputs());
            outputs.add(new Row(entry(ui, key, key.getAmount()) + (chance == null ? "" : " (" + chance + ")"), TEXT));
        }
        var catalysts = new ArrayList<Row>();
        for (EntryKey key : recipe.getCatalysts()) catalysts.add(new Row(entry(ui, key, key.getAmount()), TEXT));
        var metadata = new ArrayList<Row>();
        if (recipe.getDurationTicks() > 0) metadata.add(new Row("Time: " + recipe.getDurationTicks() + " ticks", TEXT));
        if (recipe.getEnergyCost() > 0) {
            metadata.add(new Row("Energy: " + recipe.getEnergyCost()
                    + (recipe.getEnergyUnit() == null ? "" : " " + recipe.getEnergyUnit()), TEXT));
        }
        return List.of(overview, section("Inputs", inputs), section("Outputs", outputs),
                section("Catalysts", catalysts), section("Processing", metadata));
    }

    static List<Row> amounts(OverlayGraphics ui, Map<EntryKey, Long> amounts) {
        var rows = new ArrayList<Row>();
        amounts.forEach((key, amount) -> rows.add(new Row(entry(ui, key, amount), TEXT)));
        if (rows.isEmpty()) rows.add(new Row("None", MUTED));
        return rows;
    }

    static List<Row> expected(OverlayGraphics ui, Map<EntryKey, Double> amounts) {
        var rows = new ArrayList<Row>();
        amounts.forEach((key, amount) -> rows.add(new Row(ui.expectedLabel(key, amount), TEXT)));
        return rows;
    }

    private static List<Row> section(String heading, List<Row> values) {
        var rows = new ArrayList<Row>();
        rows.add(new Row(heading, TEXT));
        if (values.isEmpty()) rows.add(new Row("None", MUTED));
        else rows.addAll(values);
        return rows;
    }

    private static String entry(OverlayGraphics ui, EntryKey key, long amount) {
        return ui.entryLabel(key, amount);
    }

    static String ellipsize(OverlayGraphics ui, String value, int width) {
        var font = ui.minecraft.font;
        if (font.width(value) <= width) return value;
        int ellipsisWidth = font.width("…");
        return width < ellipsisWidth ? "" : font.plainSubstrByWidth(value, width - ellipsisWidth) + "…";
    }

    record Row(String value, int color) {
        void render(OverlayGraphics ui, int x, int y, int width) {
            ui.text(ellipsize(ui, value, width), x, y, width, color);
            if (ui.mouseX >= x && ui.mouseX < x + width && ui.mouseY >= y && ui.mouseY < y + LINE
                    && ui.minecraft.font.width(value) > width) {
                var wrapped = ui.minecraft.font.getSplitter().splitLines(value, 220, Style.EMPTY).stream()
                        .<Component>map(line -> Component.literal(line.getString())).toList();
                ui.tooltip(wrapped);
            }
        }
    }
}
