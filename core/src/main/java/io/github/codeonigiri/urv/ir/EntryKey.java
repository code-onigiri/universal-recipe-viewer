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

    public static EntryKey item(String id, long amount) {
        return new EntryKey(Type.ITEM, id, null, amount, 1);
    }

    public EntryKey identityKey() {
        return amount == 1 && chance == 1 ? this : withAmount(1, 1);
    }

    public EntryKey baseIdentityKey() {
        return canonicalTagHash == null ? identityKey() : new EntryKey(type, id, null, 1, 1);
    }

    public EntryKey withAmount(long amount) {
        return withAmount(amount, chance);
    }

    private EntryKey withAmount(long amount, double chance) {
        return new EntryKey(type, id, canonicalTagHash, amount, chance);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof EntryKey)) return false;
        EntryKey key = (EntryKey) other;
        return type == key.type && id.equals(key.id) && Objects.equals(canonicalTagHash, key.canonicalTagHash)
                && amount == key.amount && Double.compare(chance, key.chance) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, id, canonicalTagHash, amount, chance);
    }

    @Override
    public String toString() {
        return type + " " + id + (canonicalTagHash == null ? "" : " [" + canonicalTagHash + "]")
                + " x" + amount + " (" + chance + ")";
    }
}
