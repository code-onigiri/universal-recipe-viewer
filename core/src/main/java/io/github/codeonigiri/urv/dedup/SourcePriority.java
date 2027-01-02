package io.github.codeonigiri.urv.dedup;

import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.RecipeRecord.Source;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class SourcePriority {
    public static final SourcePriority DEFAULT =
            new SourcePriority(Arrays.asList(Source.NATIVE, Source.EMI, Source.JEI, Source.REI, Source.NEI));

    private final Map<Source, Integer> ranks = new EnumMap<>(Source.class);

    public SourcePriority(List<Source> highestFirst) {
        for (Source source : highestFirst) {
            if (source == null || ranks.putIfAbsent(source, ranks.size()) != null) {
                throw new IllegalArgumentException("Source priority must contain each source exactly once");
            }
        }
        ranks.putIfAbsent(Source.NEI, ranks.size());
        if (ranks.size() != Source.values().length) {
            throw new IllegalArgumentException("Source priority must contain each source exactly once");
        }
    }

    public int compare(RecipeRecord first, RecipeRecord second) {
        return Integer.compare(ranks.get(first.getSource()), ranks.get(second.getSource()));
    }
}
