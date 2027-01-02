package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class GhostSlotDefinition {
    private final Predicate<Object> matcher;
    private final BiFunction<Object, EntryKey, List<GhostSlotTarget>> handler;

    public GhostSlotDefinition(String screenClassName, BiFunction<Object, EntryKey, List<GhostSlotTarget>> handler) {
        this(ScreenMatchers.named(screenClassName), handler);
    }

    public GhostSlotDefinition(Predicate<Object> matcher, BiFunction<Object, EntryKey, List<GhostSlotTarget>> handler) {
        this.matcher = Objects.requireNonNull(matcher, "matcher");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    /** Returns targets in absolute GUI coordinates for the entry being dragged. */
    public List<GhostSlotTarget> getGhostSlotTargets(Object screen, EntryKey entry) {
        return matcher.test(screen) ? handler.apply(screen, entry) : Collections.emptyList();
    }
}
