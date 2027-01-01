package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class CategoryDefinition {
    private final String id;
    private final String title;
    private final EntryKey icon;
    private final int width;
    private final int height;
    private final List<EntryKey> catalysts;

    private CategoryDefinition(Builder builder) {
        id = builder.id;
        title = builder.title;
        icon = builder.icon;
        width = builder.width;
        height = builder.height;
        catalysts = Collections.unmodifiableList(new ArrayList<>(builder.catalysts));
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public EntryKey getIcon() { return icon; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public List<EntryKey> getCatalysts() { return catalysts; }

    public static final class Builder {
        private final String id;
        private final List<EntryKey> catalysts = new ArrayList<>();
        private String title;
        private EntryKey icon;
        private int width = 116;
        private int height = 54;

        private Builder(String id) {
            this.id = Objects.requireNonNull(id, "id");
            this.title = id;
        }

        public Builder title(String title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        public Builder icon(EntryKey icon) {
            this.icon = Objects.requireNonNull(icon, "icon");
            return this;
        }

        public Builder size(int width, int height) {
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("Category size must be positive");
            this.width = width;
            this.height = height;
            return this;
        }

        public Builder catalyst(EntryKey catalyst) {
            catalysts.add(Objects.requireNonNull(catalyst, "catalyst"));
            return this;
        }

        public CategoryDefinition build() {
            return new CategoryDefinition(this);
        }
    }
}
