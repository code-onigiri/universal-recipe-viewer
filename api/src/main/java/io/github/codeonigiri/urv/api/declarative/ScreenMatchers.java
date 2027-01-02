package io.github.codeonigiri.urv.api.declarative;

import java.util.Objects;
import java.util.function.Predicate;

final class ScreenMatchers {
    private ScreenMatchers() {
    }

    static Predicate<Object> named(String className) {
        Objects.requireNonNull(className, "className");
        return screen -> {
            if (screen == null) return false;
            for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
                if (type.getName().equals(className)) return true;
            }
            return false;
        };
    }
}
