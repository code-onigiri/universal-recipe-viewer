package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ViewerStateCodec {
    private ViewerStateCodec() {
    }

    public static String encode(ViewerStateSnapshot snapshot) {
        ViewerStateSnapshot state = snapshot == null ? ViewerStateSnapshot.empty() : snapshot;
        List<Map<String, Object>> favorites = new ArrayList<>();
        for (EntryKey key : state.getFavorites()) favorites.add(encodeEntry(key));
        List<Map<String, Object>> defaults = new ArrayList<>();
        state.getDefaultRecipes().forEach((key, recipe) -> defaults.add(
                object("entry", encodeEntry(key), "recipeId", recipe)));
        return StateJson.write(object(
                "favorites", favorites,
                "pinnedTarget", state.getPinnedTarget() == null ? null : encodeEntry(state.getPinnedTarget()),
                "batchSize", state.getBatchSize(),
                "defaultRecipes", defaults,
                "comparisonRecipes", state.getComparisonRecipes(),
                "mode", state.getMode().name(),
                "workspaceComparing", state.isWorkspaceComparing(),
                "flowchartPanX", state.getFlowchartPanX(),
                "flowchartPanY", state.getFlowchartPanY(),
                "flowchartZoom", state.getFlowchartZoom()));
    }

    public static ViewerStateSnapshot decode(String json) {
        if (json == null) return ViewerStateSnapshot.empty();
        Object value;
        try {
            value = StateJson.read(json);
        } catch (IllegalArgumentException malformed) {
            return ViewerStateSnapshot.empty();
        }
        if (!(value instanceof Map)) return ViewerStateSnapshot.empty();
        Map<?, ?> root = (Map<?, ?>) value;
        List<EntryKey> favorites = new ArrayList<>();
        for (Object favorite : list(root.get("favorites"))) {
            EntryKey entry = decodeEntry(favorite);
            if (entry != null) favorites.add(entry);
        }
        Map<EntryKey, String> defaults = new LinkedHashMap<>();
        for (Object defaultRecipe : list(root.get("defaultRecipes"))) {
            if (!(defaultRecipe instanceof Map)) continue;
            Map<?, ?> fields = (Map<?, ?>) defaultRecipe;
            EntryKey entry = decodeEntry(fields.get("entry"));
            String recipeId = string(fields.get("recipeId"));
            if (entry != null && recipeId != null) defaults.put(entry, recipeId);
        }
        List<String> comparisons = new ArrayList<>();
        for (Object comparison : list(root.get("comparisonRecipes"))) {
            if (comparison instanceof String) comparisons.add((String) comparison);
        }
        double zoom = finiteDouble(root.get("flowchartZoom"), 1);
        return new ViewerStateSnapshot(favorites, decodeEntry(root.get("pinnedTarget")),
                Math.max(1, longValue(root.get("batchSize"), 1)), defaults, comparisons, mode(root.get("mode")),
                Boolean.TRUE.equals(root.get("workspaceComparing")),
                finiteDouble(root.get("flowchartPanX"), 0), finiteDouble(root.get("flowchartPanY"), 0),
                zoom > 0 ? zoom : 1);
    }

    private static Map<String, Object> encodeEntry(EntryKey key) {
        double chance = key.getChance();
        return object("domain", key.getDomain(), "id", key.getId(), "unit", key.getUnit(),
                "amount", key.getAmount(), "nbtHash", key.getCanonicalTagHash(),
                "chance", Double.isFinite(chance) ? chance : Double.toString(chance));
    }

    private static EntryKey decodeEntry(Object value) {
        if (!(value instanceof Map)) return null;
        Map<?, ?> fields = (Map<?, ?>) value;
        String id = string(fields.get("id"));
        String domain = string(fields.get("domain"));
        if (id == null || (domain != null && domain.trim().isEmpty())) return null;
        if (domain == null) domain = EntryDomain.ITEM.getId();
        String unit = string(fields.get("unit"));
        if (unit == null) unit = defaultUnit(domain);
        Object chanceField = fields.get("chance");
        double chance = finiteDouble(chanceField, 1);
        if ("NaN".equals(chanceField) || "Infinity".equals(chanceField) || "-Infinity".equals(chanceField)) {
            chance = Double.parseDouble((String) chanceField);
        }
        return EntryKey.of(EntryDomain.custom(domain, unit), id, string(fields.get("nbtHash")),
                longValue(fields.get("amount"), 1), chance);
    }

    private static String defaultUnit(String domain) {
        switch (domain) {
            case "fluid": return EntryDomain.FLUID.getDefaultUnit();
            case "gas": return EntryDomain.GAS.getDefaultUnit();
            case "chemical": return EntryDomain.CHEMICAL.getDefaultUnit();
            case "energy": return EntryDomain.ENERGY.getDefaultUnit();
            default: return "";
        }
    }

    private static ViewerMode mode(Object value) {
        for (ViewerMode mode : ViewerMode.values()) {
            if (mode.name().equals(value)) return mode;
        }
        return ViewerMode.EMI_LIKE;
    }

    private static double finiteDouble(Object value, double fallback) {
        if (!(value instanceof StateJson.Numeric)) return fallback;
        try {
            double number = ((StateJson.Numeric) value).doubleValue();
            return Double.isFinite(number) ? number : fallback;
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static long longValue(Object value, long fallback) {
        if (!(value instanceof StateJson.Numeric)) return fallback;
        try {
            return ((StateJson.Numeric) value).longValue();
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static String string(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static List<?> list(Object value) {
        return value instanceof List ? (List<?>) value : Collections.emptyList();
    }

    private static Map<String, Object> object(Object... fields) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < fields.length; i += 2) result.put((String) fields[i], fields[i + 1]);
        return result;
    }
}
