package io.github.codeonigiri.urv.dedup;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CategoryNormalizerTest {
    @ParameterizedTest
    @CsvSource({
            "crafting, crafting",
            "EMI:Crafting, crafting",
            "minecraft:crafting, crafting",
            "minecraft:plugins/crafting, crafting",
            "minecraft:furnace, smelting",
            "minecraft:plugins/stone_cutting, stonecutting",
            "minecraft:campfire_cooking, campfire",
            "emi:anvil_repairing, anvil",
            "emi:grinding, grindstone",
            "minecraft:compostable, composting",
            "roughlyenoughitems:plugins/information, info",
            "'   Test:Crafting   ', test:crafting",
            "EMI:World_Interaction, emi:world_interaction",
            "minecraft:custom, minecraft:custom",
            "minecraft:plugins/custom, minecraft:plugins/custom",
            "'  ', ''"
    })
    void normalizesOnlyKnownAliases(String input, String expected) {
        assertEquals(expected, CategoryNormalizer.normalize(input));
    }
}
