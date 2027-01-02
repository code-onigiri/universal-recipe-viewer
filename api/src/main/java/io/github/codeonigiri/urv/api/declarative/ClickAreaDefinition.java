package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ClickAreaDefinition {
    private final Predicate<Object> matcher;
    private final Function<Object, List<RecipeClickArea>> provider;
    private final RecipeClickArea fixed;

    public ClickAreaDefinition(String screenClassName, Function<Object, List<RecipeClickArea>> provider) {
        this(ScreenMatchers.named(screenClassName), provider);
    }

    public ClickAreaDefinition(Predicate<Object> matcher, Function<Object, List<RecipeClickArea>> provider) {
        this.matcher = Objects.requireNonNull(matcher, "matcher");
        this.provider = Objects.requireNonNull(provider, "provider");
        this.fixed = null;
    }

    public ClickAreaDefinition(String screenClassName, GuiRect area, List<String> categoryIds) {
        this(screenClassName, area, categoryIds, null);
    }

    public ClickAreaDefinition(String screenClassName, GuiRect area, List<String> categoryIds, String tooltip) {
        this(ScreenMatchers.named(screenClassName), area, categoryIds, tooltip);
    }

    public ClickAreaDefinition(Predicate<Object> matcher, GuiRect area, List<String> categoryIds) {
        this(matcher, area, categoryIds, null);
    }

    public ClickAreaDefinition(Predicate<Object> matcher, GuiRect area, List<String> categoryIds, String tooltip) {
        this.matcher = Objects.requireNonNull(matcher, "matcher");
        this.provider = null;
        this.fixed = new RecipeClickArea(area, categoryIds, tooltip);
    }

    /** Providers return absolute coordinates; fixed rectangles are relative to the screen's GUI origin. */
    public List<RecipeClickArea> getRecipeClickAreas(Object screen, int originX, int originY) {
        if (!matcher.test(screen)) return Collections.emptyList();
        if (fixed == null) return provider.apply(screen);
        GuiRect area = fixed.getArea();
        GuiRect absolute = new GuiRect(Math.addExact(originX, area.getX()), Math.addExact(originY, area.getY()),
                area.getWidth(), area.getHeight());
        return Collections.singletonList(new RecipeClickArea(absolute, fixed.getCategoryIds(), fixed.getTooltip()));
    }
}
