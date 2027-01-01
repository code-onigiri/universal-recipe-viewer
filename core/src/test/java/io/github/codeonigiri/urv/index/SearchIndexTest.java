package io.github.codeonigiri.urv.index;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchIndexTest {
    private final IndexEntry iron = entry("iron_ingot", "Iron Ingot", "minecraft", "Minecraft", "forge:ingots", "Metal bar");
    private final IndexEntry gold = entry("gold_ingot", "ゴールド", "minecraft", "Minecraft", "forge:ingots", "Shiny metal");
    private final IndexEntry tin = entry("tin_dust", "Tin Dust", "tech", "Tech Tools", "forge:dusts", "Fine powder");

    @Test
    void searchesFieldsWithAndOrNegationAndKanaNormalization() {
        SearchIndex index = new SearchIndex();
        index.rebuildAsync(Arrays.asList(iron, gold, tin)).join();
        assertEquals(Collections.singletonList(iron), index.search("IRON ingot"));
        assertEquals(Collections.singletonList(tin), index.search("@tools"));
        assertEquals(Arrays.asList(iron, gold), index.search("@Minecraft #ingots $metal"));
        assertEquals(Arrays.asList(gold, tin), index.search("$shiny | #dusts -@minecraft"));
        assertEquals(Collections.singletonList(gold), index.search("ごーるど"));
        assertEquals(Collections.singletonList(gold), index.search("ｺﾞｰﾙﾄﾞ"));
        assertEquals(Collections.singletonList(tin), index.search("-#ingots"));
        assertEquals(Arrays.asList(iron, gold, tin), index.search(" "));
        assertTrue(index.search("#missing | @missing").isEmpty());
    }

    @Test
    void rebuildPublishesACopyAndReplacesTheOldSnapshot() {
        SearchIndex index = new SearchIndex();
        assertTrue(index.search("").isEmpty());
        List<IndexEntry> source = new ArrayList<>(Arrays.asList(iron, gold));
        index.rebuildAsync(source);
        index.rebuildAsync(Collections.singletonList(tin)).join();
        source.clear();
        assertEquals(Collections.singletonList(tin), index.search(""));
        index.rebuildAsync(Collections.emptyList()).join();
        assertTrue(index.search("").isEmpty());
    }

    @Test
    void preservesSearchableTagsAndFallbackTooltipWhenMergingViewerMetadata() {
        IndexEntry vanilla = entry("oak_log", "Oak Log", "minecraft", "Minecraft", "minecraft:logs", "Bark");
        IndexEntry emi = new IndexEntry(vanilla.getKey(), "EMI Oak Log", "minecraft", "Minecraft",
                Collections.emptyList(), Collections.emptyList());
        IndexEntry merged = vanilla.withPreferredMetadata(emi);
        SearchIndex index = new SearchIndex();
        index.rebuildAsync(Collections.singletonList(merged)).join();
        assertEquals(Collections.singletonList(merged), index.search("EMI #minecraft:logs $bark"));

        IndexEntry tagged = new IndexEntry(vanilla.getKey(), "Tagged Oak Log", "minecraft", "Minecraft",
                Arrays.asList("minecraft:logs", "c:wood"), Collections.singletonList("Bridge tooltip"));
        IndexEntry union = merged.withPreferredMetadata(tagged);
        assertEquals(Arrays.asList("minecraft:logs", "c:wood"), union.getTags());
        assertEquals(Collections.singletonList("Bridge tooltip"), union.getTooltipLines());
    }

    @Test
    void parsesFieldsAndIgnoresIncompleteTokensAndClauses() {
        SearchQueryParser parser = new SearchQueryParser();
        List<List<SearchQuery.Term>> clauses = parser.parse(" | Iron -@FOrge | #Bars $metal - @ |").getClauses();
        assertEquals(2, clauses.size());
        assertEquals(2, clauses.get(0).size());
        assertEquals(2, clauses.get(1).size());
        assertEquals(SearchQuery.Field.NAME, clauses.get(0).get(0).getField());
        SearchQuery.Term mod = clauses.get(0).get(1);
        assertEquals(SearchQuery.Field.MOD, mod.getField());
        assertEquals("forge", mod.getText());
        assertTrue(mod.isNegated());
        assertEquals(SearchQuery.Field.TAG, clauses.get(1).get(0).getField());
        assertEquals(SearchQuery.Field.TOOLTIP, clauses.get(1).get(1).getField());
        assertTrue(parser.parse("| - # |").getClauses().isEmpty());
    }

    private static IndexEntry entry(String id, String name, String modId, String modName, String tag, String tooltip) {
        return new IndexEntry(EntryKey.item(modId + ":" + id, 1), name, modId, modName,
                Collections.singletonList(tag), Collections.singletonList(tooltip));
    }
}
