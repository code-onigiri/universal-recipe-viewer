package io.github.codeonigiri.urv.spi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class RecipeClickArea {
    private final GuiRect area;
    private final List<String> categoryIds;
    private final String tooltip;

    public RecipeClickArea(GuiRect area, List<String> categoryIds) {
        this(area, categoryIds, null);
    }

    public RecipeClickArea(GuiRect area, List<String> categoryIds, String tooltip) {
        this.area = Objects.requireNonNull(area, "area");
        List<String> ids = new ArrayList<>(categoryIds);
        for (String id : ids) Objects.requireNonNull(id, "categoryId");
        this.categoryIds = Collections.unmodifiableList(ids);
        this.tooltip = tooltip;
    }

    public GuiRect getArea() { return area; }
    public List<String> getCategoryIds() { return categoryIds; }
    public String getTooltip() { return tooltip; }
    public boolean contains(double x, double y) { return area.contains(x, y); }
}
