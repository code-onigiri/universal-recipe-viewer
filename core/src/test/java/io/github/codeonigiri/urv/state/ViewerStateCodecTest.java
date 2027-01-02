package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewerStateCodecTest {
    @Test
    void roundTripsAllFieldsAndFullEntryMetadata() {
        EntryKey custom = EntryKey.of(EntryDomain.custom("test:heat", "°C"), "test:🌡", "tag\n\\\"", Long.MAX_VALUE,
                0.625).withUnit(" \t \r \b \f \0 ");
        EntryKey fluid = EntryKey.fluid("test:water", 120, "droplets");
        EntryKey item = new EntryKey(EntryKey.Type.ITEM, "test:item", null, 42, Double.NaN);
        ViewerStateSnapshot original = new ViewerStateSnapshot(Arrays.asList(item, custom, fluid), custom, 9007199254740993L,
                Collections.singletonMap(custom, "test:heat\n\\\""), Arrays.asList("test:one", "test:two"),
                ViewerMode.WORKSPACE, true, -40.125, 100.5, 1.75);
        String json = ViewerStateCodec.encode(original);
        ViewerStateSnapshot decoded = ViewerStateCodec.decode(json);
        assertEquals(original.getFavorites(), decoded.getFavorites());
        assertEquals(custom, decoded.getPinnedTarget());
        assertEquals(original.getBatchSize(), decoded.getBatchSize());
        assertEquals(original.getDefaultRecipes(), decoded.getDefaultRecipes());
        assertEquals(original.getComparisonRecipes(), decoded.getComparisonRecipes());
        assertEquals(ViewerMode.WORKSPACE, decoded.getMode());
        assertTrue(decoded.isWorkspaceComparing());
        assertEquals(-40.125, decoded.getFlowchartPanX());
        assertEquals(100.5, decoded.getFlowchartPanY());
        assertEquals(1.75, decoded.getFlowchartZoom());
        assertEquals(json, ViewerStateCodec.encode(decoded));
    }

    @Test
    void defaultsMissingAndMalformedFieldsWithoutLosingValidFields() {
        ViewerStateSnapshot decoded = ViewerStateCodec.decode(
                " { \"favorites\": [{\"id\":\"test:item\",\"unknown\":[true, null, -2.5E+3]}, null, {},"
                + " {\"id\":\"test:fluid\",\"domain\":\"fluid\"}], \"comparisonRecipes\": [\"good\",1], "
                + "\"batchSize\": -2, \"mode\":\"FUTURE\", \"workspaceComparing\": \"true\", \"flowchartPanX\": 1e999, "
                + "\"flowchartZoom\": 0, \"defaultRecipes\": [[\"ignored\"]], \"future\": {\"a\":\"a\\/b\"} } ");
        assertEquals(Arrays.asList(EntryKey.item("test:item", 1), EntryKey.fluid("test:fluid", 1)), decoded.getFavorites());
        assertEquals(Collections.singletonList("good"), decoded.getComparisonRecipes());
        assertNull(decoded.getPinnedTarget());
        assertEquals(1, decoded.getBatchSize());
        assertTrue(decoded.getDefaultRecipes().isEmpty());
        assertEquals(ViewerMode.EMI_LIKE, decoded.getMode());
        assertFalse(decoded.isWorkspaceComparing());
        assertEquals(0, decoded.getFlowchartPanX());
        assertEquals(0, decoded.getFlowchartPanY());
        assertEquals(1, decoded.getFlowchartZoom());
    }

    @Test
    void missingOrCorruptDocumentsReturnEmptySnapshots() {
        String empty = ViewerStateCodec.encode(ViewerStateSnapshot.empty());
        String deeplyNested = String.join("", Collections.nCopies(1000, "["));
        for (String bad : Arrays.asList(null, "", "null", "[]", "{", "{} trailing", "{\"foo\":[1,]}",
                "{\"foo\":01}", "{\"foo\":\"\\u01xx\"}", "{\"foo\":1e+}", "{\"foo\":" + deeplyNested)) {
            assertEquals(empty, ViewerStateCodec.encode(ViewerStateCodec.decode(bad)), bad);
        }
        assertEquals(empty, ViewerStateCodec.encode(ViewerStateCodec.decode("{}")));
    }
}
