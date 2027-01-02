package io.github.codeonigiri.urv.state;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

final class StateJson {
    private StateJson() {
    }

    static String write(Map<String, Object> document) {
        StringBuilder json = new StringBuilder();
        writeValue(json, document);
        return json.toString();
    }

    private static void writeValue(StringBuilder json, Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) {
            json.append(value);
        } else if (value instanceof Map) {
            json.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> field : ((Map<?, ?>) value).entrySet()) {
                if (!first) json.append(',');
                first = false;
                quote(json, (String) field.getKey());
                json.append(':');
                writeValue(json, field.getValue());
            }
            json.append('}');
        } else if (value instanceof Iterable) {
            json.append('[');
            boolean first = true;
            for (Object element : (Iterable<?>) value) {
                if (!first) json.append(',');
                first = false;
                writeValue(json, element);
            }
            json.append(']');
        } else {
            quote(json, (String) value);
        }
    }

    private static void quote(StringBuilder json, String string) {
        json.append('"');
        for (int i = 0; i < string.length(); i++) {
            char c = string.charAt(i);
            if (c == '"' || c == '\\') {
                json.append('\\').append(c);
            } else if (c < ' ' || Character.isSurrogate(c)) {
                json.append("\\u");
                for (int shift = 12; shift >= 0; shift -= 4) json.append(Character.forDigit((c >> shift) & 15, 16));
            } else {
                json.append(c);
            }
        }
        json.append('"');
    }

    static Object read(String json) {
        StateJsonReader reader = new StateJsonReader(json);
        Object value = reader.value(0);
        reader.space();
        if (reader.index != json.length()) throw reader.invalid();
        return value;
    }

    static final class Numeric {
        private final String text;

        private Numeric(String text) { this.text = text; }
        long longValue() { return Long.parseLong(text); }
        double doubleValue() { return Double.parseDouble(text); }
    }

    private static final class StateJsonReader {
        private final String json;
        private int index;

        private StateJsonReader(String json) { this.json = json; }

        private Object value(int depth) {
            if (depth > 64) throw invalid();
            space();
            switch (peek()) {
                case '{':
                    index++;
                    Map<String, Object> object = new LinkedHashMap<>();
                    space();
                    if (!take('}')) {
                        do {
                            space();
                            String name = string();
                            space();
                            expect(':');
                            object.put(name, value(depth + 1));
                            space();
                        } while (take(','));
                        expect('}');
                    }
                    return object;
                case '[':
                    index++;
                    ArrayList<Object> array = new ArrayList<>();
                    space();
                    if (!take(']')) {
                        do {
                            array.add(value(depth + 1));
                            space();
                        } while (take(','));
                        expect(']');
                    }
                    return array;
                case '"': return string();
                case 't': return literal("true", Boolean.TRUE);
                case 'f': return literal("false", Boolean.FALSE);
                case 'n': return literal("null", null);
                default: return number();
            }
        }

        private Object literal(String token, Object result) {
            if (!json.startsWith(token, index)) throw invalid();
            index += token.length();
            return result;
        }

        private Numeric number() {
            int start = index;
            take('-');
            if (!take('0')) digits();
            if (take('.')) digits();
            if (take('e') || take('E')) {
                if (!take('+')) take('-');
                digits();
            }
            return new Numeric(json.substring(start, index));
        }

        private void digits() {
            int start = index;
            while (peek() >= '0' && peek() <= '9') index++;
            if (start == index) throw invalid();
        }

        private String string() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (index < json.length()) {
                char c = json.charAt(index++);
                if (c == '"') return result.toString();
                if (c < ' ') throw invalid();
                if (c == '\\') c = escape();
                result.append(c);
            }
            throw invalid();
        }

        private char escape() {
            if (index == json.length()) throw invalid();
            char escaped = json.charAt(index++);
            switch (escaped) {
                case '"': case '\\': case '/': return escaped;
                case 'b': return '\b';
                case 'f': return '\f';
                case 'n': return '\n';
                case 'r': return '\r';
                case 't': return '\t';
                case 'u':
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        if (index == json.length()) throw invalid();
                        char c = json.charAt(index++);
                        int digit = Character.digit(c, 16);
                        if (c > 127 || digit < 0) throw invalid();
                        code = (code << 4) | digit;
                    }
                    return (char) code;
                default: throw invalid();
            }
        }

        private void space() {
            while (peek() == ' ' || peek() == '\n' || peek() == '\r' || peek() == '\t') index++;
        }

        private int peek() { return index < json.length() ? json.charAt(index) : -1; }

        private boolean take(char expected) {
            if (peek() != expected) return false;
            index++;
            return true;
        }

        private void expect(char expected) {
            if (!take(expected)) throw invalid();
        }

        private IllegalArgumentException invalid() {
            return new IllegalArgumentException("Invalid viewer state JSON at offset " + index);
        }
    }
}
