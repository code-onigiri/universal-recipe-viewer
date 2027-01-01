package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.mc.platform.OutputChance;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class ExportedReiCategory implements DisplayCategory<ExportedReiDisplay> {
    private final ExportedRecipes.Category category;
    private final CategoryIdentifier<ExportedReiDisplay> id;

    ExportedReiCategory(ExportedRecipes.Category category) {
        this.category = category;
        this.id = CategoryIdentifier.of(category.id());
    }

    @Override public CategoryIdentifier<ExportedReiDisplay> getCategoryIdentifier() { return id; }
    @Override public Component getTitle() { return Component.literal(category.definition().getTitle()); }
    @Override public Renderer getIcon() { return ExportedReiDisplay.stack(category.definition().getIcon()); }
    @Override public int getDisplayWidth(ExportedReiDisplay display) { return category.width() + 8; }
    @Override public int getDisplayHeight() { return category.height() + 8; }

    @Override
    public List<Widget> setupDisplay(ExportedReiDisplay display, Rectangle bounds) {
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        for (var widget : display.layout().getWidgets()) {
            int x = bounds.x + 4 + widget.getX();
            int y = bounds.y + 4 + widget.getY();
            if (widget instanceof SlotWidget slot) {
                var view = Widgets.createSlot(new Point(x + 1, y + 1))
                        .entries(slotEntries(slot, display));
                switch (slot.getRole()) {
                    case INPUT -> view.markInput();
                    case OUTPUT -> view.markOutput();
                    case CATALYST -> view.unmarkInputOrOutput();
                }
                widgets.add(view);
            } else if (widget instanceof LabelWidget label) {
                widgets.add(Widgets.createLabel(new Point(x, y), Component.literal(label.getText())).leftAligned());
            } else if (widget instanceof ArrowWidget arrow) {
                var view = Widgets.createArrow(new Point(x, y));
                widgets.add(arrow.getDurationTicks() > 0 ? view.animationDurationTicks(arrow.getDurationTicks())
                        : view.disableAnimation());
            }
        }
        return widgets;
    }

    private static EntryIngredient slotEntries(SlotWidget slot, ExportedReiDisplay display) {
        if (slot.getRole() != SlotWidget.Role.OUTPUT) return ExportedReiDisplay.ingredient(slot.getAlternatives());
        var entries = EntryIngredient.builder();
        for (var entry : slot.getAlternatives()) {
            var stack = ExportedReiDisplay.stack(entry);
            if (stack.isEmpty()) continue;
            String chance = OutputChance.label(entry, display.recipe().getOutputs());
            entries.add(chance == null ? stack : stack.tooltip(Component.literal(chance)));
        }
        return entries.build();
    }
}
