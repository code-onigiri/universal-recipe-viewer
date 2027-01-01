package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class LayoutBuilder {
    private final int width;
    private final int height;
    private final List<Widget> widgets = new ArrayList<>();

    public LayoutBuilder(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Layout size must be positive");
        this.width = width;
        this.height = height;
    }

    public LayoutBuilder slot(int x, int y, Role role, EntryKey... alternatives) {
        return slot(x, y, role, Arrays.asList(alternatives));
    }

    public LayoutBuilder slot(int x, int y, Role role, List<EntryKey> alternatives) {
        for (EntryKey entry : alternatives) Objects.requireNonNull(entry, "alternative");
        widgets.add(new SlotWidget(x, y, Objects.requireNonNull(role, "role"), alternatives));
        return this;
    }

    public LayoutBuilder arrow(int x, int y, int durationTicks) {
        if (durationTicks < 0) throw new IllegalArgumentException("Duration cannot be negative");
        widgets.add(new ArrowWidget(x, y, durationTicks));
        return this;
    }

    public LayoutBuilder label(int x, int y, String text) {
        widgets.add(new LabelWidget(x, y, Objects.requireNonNull(text, "text")));
        return this;
    }

    public DeclarativeWidgetTree build() {
        return new DeclarativeWidgetTree(width, height, widgets);
    }
}
