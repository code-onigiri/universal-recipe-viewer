package io.github.codeonigiri.urv.mc.bridge;

import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.mc.exporter.UrvPluginManager;

import java.util.Collection;
import java.util.Locale;

public final class BridgeIngredientDomains {
    private BridgeIngredientDomains() {}

    public static EntryDomain classify(String typeId, String ingredientId) {
        return classify(typeId, ingredientId, UrvPluginManager.getPluginData().getDomains());
    }

    static EntryDomain classify(String typeId, String ingredientId, Collection<EntryDomain> registered) {
        for (EntryDomain domain : registered) {
            if (domain.getId().equals(typeId)) return domain;
        }
        EntryDomain known = knownDomain(typeId);
        if (known == null) known = knownDomain(ingredientId);
        return known == null ? EntryDomain.custom(typeId, "") : known;
    }

    private static EntryDomain knownDomain(String id) {
        if (id == null) return null;
        String tokens = id.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
        if (hasToken(tokens, "gas", "gases")) return EntryDomain.GAS;
        if (hasToken(tokens, "chemical", "chemicals", "slurry", "pigment", "infuse", "infusion")) {
            return EntryDomain.CHEMICAL;
        }
        if (hasToken(tokens, "energy", "power", "fe")) return EntryDomain.ENERGY;
        if (hasToken(tokens, "fluid", "fluids")) return EntryDomain.FLUID;
        return null;
    }

    private static boolean hasToken(String id, String... words) {
        for (String token : id.split("[^a-z0-9]+")) {
            for (String word : words) {
                if (token.equals(word)) return true;
            }
        }
        return false;
    }
}
