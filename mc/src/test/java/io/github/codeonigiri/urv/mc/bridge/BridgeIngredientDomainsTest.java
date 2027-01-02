package io.github.codeonigiri.urv.mc.bridge;

import io.github.codeonigiri.urv.ir.EntryDomain;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BridgeIngredientDomainsTest {
    @Test
    void recognizesViewerTypeIdentifiersAndSpecificIngredientIds() {
        assertEquals(EntryDomain.GAS, BridgeIngredientDomains.classify("mod.GasEmiStack", "test:oxygen", List.of()));
        assertEquals(EntryDomain.CHEMICAL, BridgeIngredientDomains.classify("mekanism:slurry", "test:iron", List.of()));
        assertEquals(EntryDomain.CHEMICAL, BridgeIngredientDomains.classify("test:generic", "test:red_pigment", List.of()));
        assertEquals(EntryDomain.ENERGY, BridgeIngredientDomains.classify("test:energy", "test:storage", List.of()));
        assertEquals(EntryDomain.FLUID, BridgeIngredientDomains.classify("test:fluid", "test:water", List.of()));
    }

    @Test
    void usesRegisteredCustomUnitsAndDoesNotMergeUnrecognizedTypes() {
        var power = EntryDomain.custom("test:energy", "EU");
        assertEquals(power, BridgeIngredientDomains.classify("test:energy", "test:storage", List.of(power)));
        assertEquals(EntryDomain.custom("test:heat", ""),
                BridgeIngredientDomains.classify("test:heat", "test:temperature", List.of(power)));
    }
}
