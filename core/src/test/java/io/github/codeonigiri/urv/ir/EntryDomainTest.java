package io.github.codeonigiri.urv.ir;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryDomainTest {
    @Test
    void retainsLegacyTypesAndFormatsAmounts() {
        assertEquals(new EntryKey(EntryKey.Type.FLUID, "water", null, 1000, 1), EntryKey.fluid("water", 1000));
        assertEquals("1000 mB", EntryKey.fluid("water", 1000).formatAmount());
        assertEquals("500 FE", EntryKey.energy("power", 500).formatAmount());
        assertEquals("500 EU", EntryKey.energy("power", 500, "EU").formatAmount());
        assertEquals("4", EntryKey.item("log", 4).formatAmount());
        assertEquals("chemical", EntryKey.chemical("salt", 1).getDomain());
        assertEquals("gas", EntryKey.gas("oxygen", 1).getDomain());
    }

    @Test
    void keepsDomainsAndUnitsInBothKindsOfIdentity() {
        EntryDomain domain = EntryDomain.custom("mod:heat", "K");
        EntryKey key = EntryKey.of(domain, "mod:steam", "tag", 120, 0.25);
        assertEquals(EntryKey.Type.CUSTOM, key.getType());
        assertEquals(key.withAmount(1).withChance(1), key.identityKey());
        assertEquals(EntryKey.custom(domain, "mod:steam", 1, "K"), key.baseIdentityKey());
        assertEquals(key.baseIdentityKey().hashCode(), EntryKey.custom(domain, "mod:steam", 1, "K").hashCode());
        assertNotEquals(key.identityKey(), key.withUnit("C").identityKey());
        assertNotEquals(key.baseIdentityKey(),
                EntryKey.custom(EntryDomain.custom("mod:coolant", "K"), "mod:steam", 1, "K"));
        assertTrue(key.toString().contains("mod:heat"));
        assertTrue(key.toString().contains("120 K"));
    }

    @Test
    void describesTheFirstAlternativeAndHandlesEmptyInputs() {
        IngredientNode node = SimpleIngredientNode.of(EntryKey.fluid("water", 200), EntryKey.item("ice", 1));
        assertEquals("fluid", node.getDomain());
        assertEquals("mB", node.getUnit());
        assertEquals(200, node.getAmount());
        assertEquals("item", SimpleIngredientNode.of().getDomain());
        assertEquals("", SimpleIngredientNode.of().getUnit());
        assertEquals(0, SimpleIngredientNode.of().getAmount());
    }

    @Test
    void rejectsInvalidDomainIdsAndUnits() {
        assertThrows(IllegalArgumentException.class, () -> EntryDomain.custom(" ", "K"));
        assertThrows(NullPointerException.class, () -> EntryDomain.custom("mod:heat", null));
        assertThrows(NullPointerException.class, () -> EntryKey.fluid("water", 1, null));
    }
}
