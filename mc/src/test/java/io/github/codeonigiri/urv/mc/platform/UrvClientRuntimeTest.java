package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrvClientRuntimeTest {
    @Test
    void makesPluginOnlyEntriesSearchableWithoutOverwritingBridgeMetadata() {
        var fluid = EntryKey.fluid("test:water", 100);
        var heat = EntryKey.custom(EntryDomain.custom("test:thermal", "K"), "test:heat", 30, "K");
        var recipe = RecipeBuilder.builder("test:heater", "test:heating").input(fluid)
                .input(EntryKey.item("test:fuel", 1)).output(heat).build();
        var bridgeEntry = new IndexEntry(fluid, "Water", "test", "Test", List.of(), List.of());
        var index = new LinkedHashMap<EntryKey, IndexEntry>();
        index.put(fluid.identityKey(), bridgeEntry);
        UrvClientRuntime.indexPluginEntries(index, List.of());
        assertEquals(1, index.size());
        UrvClientRuntime.indexPluginEntries(index, List.of(recipe));
        assertEquals(2, index.size());
        assertEquals(bridgeEntry, index.get(fluid.identityKey()));
        assertEquals(List.of("test:thermal"), index.get(heat.identityKey()).getTags());
        assertTrue(index.get(heat.identityKey()).getTooltipLines().contains("30 K"));
    }
}
