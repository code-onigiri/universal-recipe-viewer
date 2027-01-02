package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FluidAmountsTest {
    @Test
    void normalizesNativeBucketsWithoutChangingIdentityOrChance() {
        var fabric = FluidAmounts.fromNative("minecraft:water", "tag", 81000, 0.5, 81);
        var forge = FluidAmounts.fromNative("minecraft:water", "tag", 1000, 0.5, 1);
        assertEquals(forge, fabric);
        assertEquals("1000 mB", fabric.formatAmount());
        assertEquals("tag", fabric.getCanonicalTagHash());
        assertEquals(0.5, fabric.getChance());
        assertEquals(81000, FluidAmounts.toNative(fabric, 81));
        assertEquals(1000, FluidAmounts.toNative(fabric, 1));
    }

    @Test
    void preservesSubMillibucketAmountsAndSkipsUnrepresentableExports() {
        var fractional = FluidAmounts.fromNative("minecraft:water", null, 82, 1, 81);
        assertEquals("82 droplet", fractional.formatAmount());
        assertEquals(82, FluidAmounts.toNative(fractional, 81));
        assertEquals(0, FluidAmounts.toNative(fractional, 1));
        assertEquals(0, FluidAmounts.toNative(EntryKey.fluid("minecraft:water", Long.MAX_VALUE), 81));
        assertEquals(0, FluidAmounts.toNative(EntryKey.fluid("minecraft:water", 0), 81));
    }
}
