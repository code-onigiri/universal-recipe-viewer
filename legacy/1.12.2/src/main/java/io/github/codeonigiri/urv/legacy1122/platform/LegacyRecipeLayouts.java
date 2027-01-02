package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LegacyRecipeLayouts {
    private LegacyRecipeLayouts() {
    }

    public static DeclarativeWidgetTree grid(List<List<EntryKey>> inputs, int columns, int rows,
                                              List<EntryKey> outputs, int duration) {
        List<Widget> widgets = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            widgets.add(new SlotWidget(i % columns * 18, i / columns * 18,
                    SlotWidget.Role.INPUT, inputs.get(i)));
        }
        int height = Math.max(18 * rows, 18 * outputs.size());
        int center = (height - 18) / 2;
        int arrowX = columns * 18 + 4;
        widgets.add(new ArrowWidget(arrowX, center, duration));
        int outputX = arrowX + 28;
        int outputY = (height - 18 * outputs.size()) / 2;
        for (EntryKey output : outputs) {
            widgets.add(new SlotWidget(outputX, outputY, SlotWidget.Role.OUTPUT,
                    Collections.singletonList(output)));
            outputY += 18;
        }
        return new DeclarativeWidgetTree(outputX + 18, height, widgets);
    }
}
