package io.github.codeonigiri.urv.ir;

import java.util.Objects;

public final class EntryKey {
    public enum Type {
        ITEM(EntryDomain.ITEM), FLUID(EntryDomain.FLUID), GAS(EntryDomain.GAS),
        ENERGY(EntryDomain.ENERGY), CUSTOM(EntryDomain.CUSTOM), CHEMICAL(EntryDomain.CHEMICAL);

        private final EntryDomain domain;

        Type(EntryDomain domain) {
            this.domain = domain;
        }
    }

    private final Type type;
    private final String domain;
    private final String unit;
    private final String id;
    private final String canonicalTagHash;
    private final long amount;
    private final double chance;

    public EntryKey(Type type, String id, String canonicalTagHash, long amount, double chance) {
        this(type, id, canonicalTagHash, amount, chance, type.domain.getId(), type.domain.getDefaultUnit());
    }

    public static EntryKey of(EntryDomain domain, String id, String canonicalTagHash, long amount, double chance) {
        return new EntryKey(typeOf(domain), id, canonicalTagHash, amount, chance, domain.getId(), domain.getDefaultUnit());
    }

    private EntryKey(Type type, String id, String canonicalTagHash, long amount, double chance,
                     String domain, String unit) {
        this.type = type;
        this.domain = domain;
        this.unit = Objects.requireNonNull(unit, "unit");
        this.id = Objects.requireNonNull(id, "id");
        this.canonicalTagHash = canonicalTagHash;
        this.amount = amount;
        this.chance = chance;
    }

    private static Type typeOf(EntryDomain domain) {
        for (Type type : Type.values()) {
            if (type.domain.getId().equals(domain.getId())) return type;
        }
        return Type.CUSTOM;
    }

    public Type getType() {
        return type;
    }

    public String getDomain() { return domain; }
    public String getUnit() { return unit; }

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

    public static EntryKey fluid(String id, long amount) { return new EntryKey(Type.FLUID, id, null, amount, 1); }
    public static EntryKey fluid(String id, long amount, String unit) { return fluid(id, amount).withUnit(unit); }
    public static EntryKey gas(String id, long amount) { return new EntryKey(Type.GAS, id, null, amount, 1); }
    public static EntryKey chemical(String id, long amount) { return new EntryKey(Type.CHEMICAL, id, null, amount, 1); }
    public static EntryKey energy(String id, long amount) { return new EntryKey(Type.ENERGY, id, null, amount, 1); }
    public static EntryKey energy(String id, long amount, String unit) { return energy(id, amount).withUnit(unit); }

    public static EntryKey custom(EntryDomain domain, String id, long amount, String unit) {
        return of(domain, id, null, amount, 1).withUnit(unit);
    }

    public String formatAmount() {
        return unit.isEmpty() ? Long.toString(amount) : amount + " " + unit;
    }

    public EntryKey identityKey() {
        return amount == 1 && chance == 1 ? this : withAmount(1, 1);
    }

    public EntryKey baseIdentityKey() {
        return canonicalTagHash == null ? identityKey() : new EntryKey(type, id, null, 1, 1, domain, unit);
    }

    public EntryKey withAmount(long amount) {
        return withAmount(amount, chance);
    }

    public EntryKey withChance(double chance) {
        return withAmount(amount, chance);
    }

    public EntryKey withUnit(String unit) {
        return new EntryKey(type, id, canonicalTagHash, amount, chance, domain, unit);
    }

    private EntryKey withAmount(long amount, double chance) {
        return new EntryKey(type, id, canonicalTagHash, amount, chance, domain, unit);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof EntryKey)) return false;
        EntryKey key = (EntryKey) other;
        return type == key.type && domain.equals(key.domain) && unit.equals(key.unit)
                && id.equals(key.id) && Objects.equals(canonicalTagHash, key.canonicalTagHash)
                && amount == key.amount && Double.compare(chance, key.chance) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, domain, unit, id, canonicalTagHash, amount, chance);
    }

    @Override
    public String toString() {
        return domain + " " + id + (canonicalTagHash == null ? "" : " [" + canonicalTagHash + "]")
                + " x" + formatAmount() + " (" + chance + ")";
    }
}
