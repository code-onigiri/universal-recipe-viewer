package io.github.codeonigiri.urv.index;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class SearchIndex {
    private final SearchQueryParser parser = new SearchQueryParser();
    private volatile Snapshot snapshot = new Snapshot(Collections.emptyList());
    private long revision;

    public synchronized CompletableFuture<Void> rebuildAsync(Collection<IndexEntry> entries) {
        List<IndexEntry> copy = new ArrayList<>(entries);
        long requested = ++revision;
        return CompletableFuture.runAsync(() -> {
            Snapshot built = new Snapshot(copy);
            synchronized (this) {
                if (revision == requested) snapshot = built;
            }
        });
    }

    public List<IndexEntry> search(String query) {
        Snapshot current = snapshot;
        List<List<SearchQuery.Term>> clauses = parser.parse(query).getClauses();
        if (clauses.isEmpty()) return current.entries;
        BitSet hits = new BitSet();
        for (List<SearchQuery.Term> clause : clauses) {
            BitSet candidates = new BitSet();
            candidates.set(0, current.entries.size());
            for (SearchQuery.Term term : clause) {
                BitSet matches = current.match(term);
                if (term.isNegated()) candidates.andNot(matches);
                else candidates.and(matches);
                if (candidates.isEmpty()) break;
            }
            hits.or(candidates);
        }
        List<IndexEntry> results = new ArrayList<>();
        for (int i = hits.nextSetBit(0); i >= 0; i = hits.nextSetBit(i + 1)) results.add(current.entries.get(i));
        return Collections.unmodifiableList(results);
    }

    private static final class Snapshot {
        private final List<IndexEntry> entries;
        private final Map<SearchQuery.Field, List<List<String>>> fields = new EnumMap<>(SearchQuery.Field.class);
        private final Map<SearchQuery.Field, Map<String, BitSet>> postings = new EnumMap<>(SearchQuery.Field.class);

        Snapshot(List<IndexEntry> entries) {
            this.entries = Collections.unmodifiableList(entries);
            for (SearchQuery.Field field : SearchQuery.Field.values()) {
                fields.put(field, new ArrayList<>());
                postings.put(field, new HashMap<>());
            }
            for (int i = 0; i < entries.size(); i++) {
                IndexEntry entry = entries.get(i);
                List<String> names = new ArrayList<>(entry.getAliases());
                names.add(entry.getDisplayName());
                names.add(entry.getKey().getId());
                index(SearchQuery.Field.NAME, i, names);
                index(SearchQuery.Field.MOD, i, Arrays.asList(entry.getModId(), entry.getModName()));
                index(SearchQuery.Field.TAG, i, entry.getTags());
                index(SearchQuery.Field.TOOLTIP, i, entry.getTooltipLines());
            }
        }

        private void index(SearchQuery.Field field, int id, List<String> values) {
            List<String> normalized = new ArrayList<>();
            fields.get(field).add(normalized);
            Map<String, BitSet> grams = postings.get(field);
            for (String value : values) {
                String text = SearchQueryParser.normalize(value);
                normalized.add(text);
                for (int i = 0; i + 3 <= text.length(); i++) {
                    grams.computeIfAbsent(text.substring(i, i + 3), key -> new BitSet()).set(id);
                }
            }
        }

        BitSet match(SearchQuery.Term term) {
            String text = term.getText();
            BitSet matches = new BitSet();
            matches.set(0, entries.size());
            Map<String, BitSet> grams = postings.get(term.getField());
            for (int i = 0; i + 3 <= text.length(); i++) {
                BitSet posting = grams.get(text.substring(i, i + 3));
                if (posting == null) return new BitSet();
                matches.and(posting);
                if (matches.isEmpty()) return matches;
            }
            List<List<String>> values = fields.get(term.getField());
            for (int i = matches.nextSetBit(0); i >= 0; i = matches.nextSetBit(i + 1)) {
                boolean found = false;
                for (String value : values.get(i)) {
                    if (value.contains(text)) {
                        found = true;
                        break;
                    }
                }
                if (!found) matches.clear(i);
            }
            return matches;
        }
    }
}
