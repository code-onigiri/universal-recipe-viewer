package io.github.codeonigiri.urv.mc.bridge.jei;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JeiIngredientUidTest {
    @Test
    void recognizesUnmodifiedFluidUidsAcrossJeiVersions() {
        String id = "minecraft:water";
        String type = "jei:fluid";
        assertNull(JeiIngredientUid.metadata(type, id, id, true));
        assertNull(JeiIngredientUid.metadata(type, id, "fluid:" + id, true));
        assertNull(JeiIngredientUid.metadata(type, id, type + ":" + id, true));
    }

    @Test
    void preservesFluidSubtypeDataAndOtherIngredientMetadata() {
        String id = "minecraft:water";
        assertEquals("jei:fluid:fluid:minecraft:water:variant",
                JeiIngredientUid.metadata("jei:fluid", id, "fluid:" + id + ":variant", true));
        assertEquals("mod:chemical:mod:chemical:minecraft:water",
                JeiIngredientUid.metadata("mod:chemical", id, "mod:chemical:" + id, false));
    }
}
