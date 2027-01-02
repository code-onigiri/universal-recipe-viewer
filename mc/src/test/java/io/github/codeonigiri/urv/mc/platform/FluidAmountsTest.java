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
    void roundsFractionalAmountsWithoutChangingFluidIdentity() {
        var fractional = FluidAmounts.fromNative("minecraft:water", null, 27000, 1, 81);
        var pluginFluid = EntryKey.fluid("minecraft:water", 333);
        assertEquals(pluginFluid, fractional);
        assertEquals(pluginFluid.identityKey(), fractional.identityKey());
        assertEquals(2, FluidAmounts.fromNative("minecraft:water", null, 122, 1, 81).getAmount());
        assertEquals(1, FluidAmounts.fromNative("minecraft:water", null, 1, 1, 81).getAmount());
        assertEquals(0, FluidAmounts.fromNative("minecraft:water", null, 0, 1, 81).getAmount());
        assertEquals(0, FluidAmounts.fromNative("minecraft:water", null, -1, 1, 81).getAmount());
        assertEquals(Long.MAX_VALUE, FluidAmounts.fromNative("minecraft:water", null, Long.MAX_VALUE, 1, 1).getAmount());
    }

    @Test
    void exportsExplicitDropletsOnlyOnFabricAndSkipsUnrepresentableAmounts() {
        var droplets = EntryKey.fluid("minecraft:water", 82, "droplet");
        assertEquals(82, FluidAmounts.toNative(droplets, 81));
        assertEquals(0, FluidAmounts.toNative(droplets, 1));
        assertEquals(0, FluidAmounts.toNative(EntryKey.fluid("minecraft:water", Long.MAX_VALUE), 81));
        assertEquals(0, FluidAmounts.toNative(EntryKey.fluid("minecraft:water", 0), 81));
    }
}
