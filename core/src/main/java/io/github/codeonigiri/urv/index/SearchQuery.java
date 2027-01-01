package io.github.codeonigiri.urv.index;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SearchQuery {
    public enum Field { NAME, MOD, TAG, TOOLTIP }

    private final List<List<Term>> clauses;

    SearchQuery(List<List<Term>> clauses) {
        List<List<Term>> copy = new ArrayList<>();
        for (List<Term> clause : clauses) copy.add(Collections.unmodifiableList(new ArrayList<>(clause)));
        this.clauses = Collections.unmodifiableList(copy);
    }

    public List<List<Term>> getClauses() { return clauses; }

    public static final class Term {
        private final Field field;
        private final String text;
        private final boolean negated;

        Term(Field field, String text, boolean negated) {
            this.field = field;
            this.text = text;
            this.negated = negated;
        }

        public Field getField() { return field; }
        public String getText() { return text; }
        public boolean isNegated() { return negated; }
    }
}
