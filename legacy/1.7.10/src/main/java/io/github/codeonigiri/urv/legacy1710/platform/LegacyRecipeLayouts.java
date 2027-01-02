package io.github.codeonigiri.urv.legacy1710.platform;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LegacyRecipeLayouts {
    private static final int MAX_INPUT_OFFSET_X = 144;
    private static final int MAX_INPUT_OFFSET_Y = 90;

    private LegacyRecipeLayouts() {
    }

    public static DeclarativeWidgetTree grid(List<List<EntryKey>> inputs, int columns, int rows,
                                              List<EntryKey> outputs, int duration) {
        List<Widget> widgets = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            widgets.add(new SlotWidget(i % columns * 18, i / columns * 18,
                    SlotWidget.Role.INPUT, inputs.get(i)));
        }
        return withOutputs(widgets, columns * 18, rows * 18, outputs, duration);
    }

    public static DeclarativeWidgetTree positioned(List<SlotWidget> slots, List<EntryKey> outputs, int duration) {
        int minX = slots.stream().mapToInt(SlotWidget::getX).min().orElse(0);
        int minY = slots.stream().mapToInt(SlotWidget::getY).min().orElse(0);
        List<Widget> widgets = new ArrayList<>();
        int width = 18, height = 18;
        for (SlotWidget slot : slots) {
            int x = (int) Math.min(MAX_INPUT_OFFSET_X, (long) slot.getX() - minX);
            int y = (int) Math.min(MAX_INPUT_OFFSET_Y, (long) slot.getY() - minY);
            widgets.add(new SlotWidget(x, y, slot.getRole(), slot.getAlternatives()));
            width = Math.max(width, x + 18);
            height = Math.max(height, y + 18);
        }
        return withOutputs(widgets, width, height, outputs, duration);
    }

    private static DeclarativeWidgetTree withOutputs(List<Widget> widgets, int inputWidth, int inputHeight,
                                                     List<EntryKey> outputs, int duration) {
        int height = Math.max(inputHeight, 18 * outputs.size());
        int center = (height - 18) / 2;
        int arrowX = inputWidth + 4;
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
