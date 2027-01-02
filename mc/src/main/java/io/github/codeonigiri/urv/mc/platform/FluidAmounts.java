package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;

public final class FluidAmounts {
    //? if fabric {
    private static final long NATIVE_PER_MILLIBUCKET = 81;
    //?} else {
    /*private static final long NATIVE_PER_MILLIBUCKET = 1;
    *///?}
    private static final String DROPLET = "droplet";

    private FluidAmounts() {}

    public static EntryKey fromNative(String id, String metadata, long amount, double chance) {
        return fromNative(id, metadata, amount, chance, NATIVE_PER_MILLIBUCKET);
    }

    static EntryKey fromNative(String id, String metadata, long amount, double chance, long scale) {
        long millibuckets = 0;
        if (amount > 0) {
            long rounded = amount / scale + (amount % scale >= scale - scale / 2 ? 1 : 0);
            millibuckets = Math.max(1, rounded);
        }
        return EntryKey.of(EntryDomain.FLUID, id, metadata, millibuckets, chance);
    }

    public static long toNative(EntryKey key) {
        return toNative(key, NATIVE_PER_MILLIBUCKET);
    }

    static long toNative(EntryKey key, long scale) {
        if (key.getAmount() <= 0) return 0;
        if (EntryDomain.FLUID.getDefaultUnit().equals(key.getUnit())) {
            return key.getAmount() > Long.MAX_VALUE / scale ? 0 : key.getAmount() * scale;
        }
        if (DROPLET.equals(key.getUnit()) && scale > 1) return key.getAmount();
        return 0;
    }
}
