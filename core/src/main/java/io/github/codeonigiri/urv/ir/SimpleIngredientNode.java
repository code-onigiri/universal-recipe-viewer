package io.github.codeonigiri.urv.ir;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SimpleIngredientNode implements IngredientNode {
    private final List<EntryKey> alternatives;

    public SimpleIngredientNode(List<EntryKey> alternatives) {
        this.alternatives = Collections.unmodifiableList(new ArrayList<>(alternatives));
    }

    @Override
    public List<EntryKey> getAlternatives() {
        return alternatives;
    }
}
