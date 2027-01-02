package io.github.codeonigiri.urv.spi;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.List;

@FunctionalInterface
public interface LazyRecipeResolver {
    enum Direction { OUTPUT, INPUT }

    /** Resolves a single identity, including its metadata, without adding records to the index. */
    List<RecipeRecord> resolve(EntryKey key, Direction direction);
}
