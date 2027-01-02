package io.github.codeonigiri.urv.ir;

import java.util.Objects;

public final class EntryDomain {
    public static final EntryDomain ITEM = new EntryDomain("item", "");
    public static final EntryDomain FLUID = new EntryDomain("fluid", "mB");
    public static final EntryDomain CHEMICAL = new EntryDomain("chemical", "mB");
    public static final EntryDomain GAS = new EntryDomain("gas", "mB");
    public static final EntryDomain ENERGY = new EntryDomain("energy", "FE");
    public static final EntryDomain CUSTOM = new EntryDomain("custom", "");

    private final String id;
    private final String defaultUnit;

    private EntryDomain(String id, String defaultUnit) {
        this.id = Objects.requireNonNull(id, "id");
        if (id.trim().isEmpty()) throw new IllegalArgumentException("Domain id cannot be blank");
        this.defaultUnit = Objects.requireNonNull(defaultUnit, "defaultUnit");
    }

    public static EntryDomain custom(String id, String defaultUnit) {
        return new EntryDomain(id, defaultUnit);
    }

    public String getId() { return id; }
    public String getDefaultUnit() { return defaultUnit; }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EntryDomain)) return false;
        EntryDomain domain = (EntryDomain) other;
        return id.equals(domain.id) && defaultUnit.equals(domain.defaultUnit);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, defaultUnit);
    }
}
