package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefinitionsTest {
    @Test
    void buildsCategoryAndSnapshotsCatalysts() {
        EntryKey icon = EntryKey.item("test:mill", 1);
        CategoryDefinition.Builder builder = CategoryDefinition.builder("test:milling")
                .title("Milling").icon(icon).size(135, 62).catalyst(icon);
        CategoryDefinition category = builder.build();
        builder.catalyst(EntryKey.item("test:other", 1));

        assertEquals("test:milling", category.getId());
        assertEquals("Milling", category.getTitle());
        assertEquals(icon, category.getIcon());
        assertEquals(135, category.getWidth());
        assertEquals(62, category.getHeight());
        assertEquals(Collections.singletonList(icon), category.getCatalysts());
        assertThrows(UnsupportedOperationException.class, () -> category.getCatalysts().clear());
    }

    @Test
    void supportsCategoryDefaultsAndRejectsInvalidDimensions() {
        CategoryDefinition defaults = CategoryDefinition.builder("test:milling").build();
        assertEquals("test:milling", defaults.getTitle());
        assertNull(defaults.getIcon());
        assertTrue(defaults.getWidth() > 0);
        assertTrue(defaults.getHeight() > 0);
        assertTrue(defaults.getCatalysts().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> CategoryDefinition.builder("test:milling").size(0, 10));
    }

    @Test
    void buildsTransferMenuSlotRanges() {
        TransferDefinition.Builder builder = TransferDefinition.builder("test:milling", "test:mill_menu");
        assertEquals(0, builder.build().getRecipeSlotCount());
        assertEquals(0, builder.build().getInventorySlotCount());
        TransferDefinition transfer = builder.recipeSlots(1, 3).inventorySlots(4, 36).build();
        builder.inventorySlots(5, 30);
        assertEquals("test:milling", transfer.getCategoryId());
        assertEquals("test:mill_menu", transfer.getMenuTypeId());
        assertEquals(1, transfer.getRecipeSlotStart());
        assertEquals(3, transfer.getRecipeSlotCount());
        assertEquals(4, transfer.getInventorySlotStart());
        assertEquals(36, transfer.getInventorySlotCount());
        assertThrows(IllegalArgumentException.class, () -> builder.recipeSlots(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.inventorySlots(1, -1));
        assertThrows(IllegalArgumentException.class, () -> builder.inventorySlots(Integer.MAX_VALUE, 1));
        assertThrows(NullPointerException.class, () -> TransferDefinition.builder("test:milling", null));
    }
}
