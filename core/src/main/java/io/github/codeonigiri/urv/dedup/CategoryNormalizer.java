package io.github.codeonigiri.urv.dedup;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class CategoryNormalizer {
    private static final Map<String, String> ALIASES = new HashMap<>();

    static {
        register("crafting");
        register("smelting", "minecraft:furnace");
        register("blasting");
        register("smoking");
        register("campfire", "minecraft:campfire_cooking", "emi:campfire_cooking",
                "minecraft:plugins/campfire_cooking");
        register("stonecutting", "minecraft:plugins/stone_cutting");
        register("smithing");
        register("brewing");
        register("fuel");
        register("anvil", "emi:anvil_repairing");
        register("grindstone", "emi:grinding");
        register("composting", "minecraft:compostable");
        register("info", "minecraft:information", "minecraft:plugins/information",
                "roughlyenoughitems:plugins/information");
    }

    private CategoryNormalizer() {
    }

    public static String normalize(String categoryId) {
        String id = categoryId.trim().toLowerCase(Locale.ROOT);
        return ALIASES.getOrDefault(id, id);
    }

    private static void register(String id, String... aliases) {
        ALIASES.put("minecraft:" + id, id);
        ALIASES.put("emi:" + id, id);
        ALIASES.put("minecraft:plugins/" + id, id);
        for (String alias : aliases) ALIASES.put(alias, id);
    }
}
