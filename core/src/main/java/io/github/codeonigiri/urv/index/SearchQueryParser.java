package io.github.codeonigiri.urv.index;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SearchQueryParser {
    public SearchQuery parse(String query) {
        List<List<SearchQuery.Term>> clauses = new ArrayList<>();
        for (String part : normalize(query).split("\\|")) {
            List<SearchQuery.Term> terms = new ArrayList<>();
            for (String token : part.trim().split("\\s+")) {
                if (token.isEmpty()) continue;
                boolean negated = token.charAt(0) == '-';
                if (negated) token = token.substring(1);
                if (token.isEmpty()) continue;
                SearchQuery.Field field = SearchQuery.Field.NAME;
                switch (token.charAt(0)) {
                    case '@': field = SearchQuery.Field.MOD; break;
                    case '#': field = SearchQuery.Field.TAG; break;
                    case '$': field = SearchQuery.Field.TOOLTIP; break;
                    default: break;
                }
                if (field != SearchQuery.Field.NAME) token = token.substring(1);
                if (!token.isEmpty()) terms.add(new SearchQuery.Term(field, token, negated));
            }
            if (!terms.isEmpty()) clauses.add(terms);
        }
        return new SearchQuery(clauses);
    }

    static String normalize(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            result.append((c >= 'ァ' && c <= 'ヶ') || c == 'ヽ' || c == 'ヾ' ? (char) (c - 0x60) : c);
        }
        return result.toString();
    }
}
