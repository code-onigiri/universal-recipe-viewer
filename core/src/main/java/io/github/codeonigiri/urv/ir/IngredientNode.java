package io.github.codeonigiri.urv.ir;

import java.util.List;

public interface IngredientNode {
    List<EntryKey> getAlternatives();

    default String getDomain() {
        List<EntryKey> alternatives = getAlternatives();
        return alternatives.isEmpty() ? EntryDomain.ITEM.getId() : alternatives.get(0).getDomain();
    }

    default String getUnit() {
        List<EntryKey> alternatives = getAlternatives();
        return alternatives.isEmpty() ? "" : alternatives.get(0).getUnit();
    }

    default long getAmount() {
        List<EntryKey> alternatives = getAlternatives();
        return alternatives.isEmpty() ? 0 : alternatives.get(0).getAmount();
    }
}
