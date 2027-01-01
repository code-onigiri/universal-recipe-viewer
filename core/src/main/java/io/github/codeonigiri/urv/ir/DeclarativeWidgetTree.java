package io.github.codeonigiri.urv.ir;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DeclarativeWidgetTree implements WidgetTree {
    private final int width;
    private final int height;
    private final List<Widget> widgets;

    public DeclarativeWidgetTree(int width, int height, List<? extends Widget> widgets) {
        this.width = width;
        this.height = height;
        this.widgets = Collections.unmodifiableList(new ArrayList<>(widgets));
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public List<Widget> getWidgets() { return widgets; }

    public abstract static class Widget {
        private final int x;
        private final int y;

        protected Widget(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public int getX() { return x; }
        public int getY() { return y; }
    }

    public static final class SlotWidget extends Widget {
        public enum Role { INPUT, OUTPUT, CATALYST }

        private final Role role;
        private final List<EntryKey> alternatives;

        public SlotWidget(int x, int y, Role role, List<EntryKey> alternatives) {
            super(x, y);
            this.role = role;
            this.alternatives = Collections.unmodifiableList(new ArrayList<>(alternatives));
        }

        public Role getRole() { return role; }
        public List<EntryKey> getAlternatives() { return alternatives; }
    }

    public static final class ArrowWidget extends Widget {
        private final int durationTicks;

        public ArrowWidget(int x, int y, int durationTicks) {
            super(x, y);
            this.durationTicks = durationTicks;
        }

        public int getDurationTicks() { return durationTicks; }
    }

    public static final class LabelWidget extends Widget {
        private final String text;

        public LabelWidget(int x, int y, String text) {
            super(x, y);
            this.text = text;
        }

        public String getText() { return text; }
    }
}
