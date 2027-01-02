package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.spi.GuiRect;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ExclusionZoneDefinition {
    private final Predicate<Object> matcher;
    private final Function<Object, List<GuiRect>> provider;

    public ExclusionZoneDefinition(String screenClassName, Function<Object, List<GuiRect>> provider) {
        this(ScreenMatchers.named(screenClassName), provider);
    }

    public ExclusionZoneDefinition(Predicate<Object> matcher, Function<Object, List<GuiRect>> provider) {
        this.matcher = Objects.requireNonNull(matcher, "matcher");
        this.provider = Objects.requireNonNull(provider, "provider");
    }

    /** Returns exclusion rectangles in absolute GUI coordinates. */
    public List<GuiRect> getExclusionZones(Object screen) {
        return matcher.test(screen) ? provider.apply(screen) : Collections.emptyList();
    }
}
