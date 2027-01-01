package io.github.codeonigiri.urv.ir;

import java.util.Objects;

public final class EntryKey {
    public enum Type {
        ITEM, FLUID, GAS, ENERGY, CUSTOM
    }

    private final Type type;
    private final String id;
    private final String canonicalTagHash;
    private final long amount;
    private final double chance;

    public EntryKey(Type type, String id, String canonicalTagHash, long amount, double chance) {
        this.type = Objects.requireNonNull(type, "type");
        this.id = Objects.requireNonNull(id, "id");
        this.canonicalTagHash = canonicalTagHash;
        this.amount = amount;
        this.chance = chance;
    }

    public Type getType() {
        return type;
    }

    public String getId() {
        return id;
    }

    public String getCanonicalTagHash() {
        return canonicalTagHash;
    }

    public long getAmount() {
        return amount;
    }

    public double getChance() {
        return chance;
    }
}
