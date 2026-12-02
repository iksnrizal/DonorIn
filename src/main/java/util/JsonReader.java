package util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pembaca JSON sederhana untuk objek dan larik. */
public final class JsonReader {
    private JsonReader() {}
    public static Object baca(String json) {
        return new Parser(json).parse();
    }
    private static final class Parser {
        private final String text;
        private int index;
        Parser(String text) { this.text = text; }
        Object parse() {
            skip();
            if (index >= text.length()) throw new IllegalArgumentException("JSON kosong");
            Object value = parseValue();
            skip();
            if (index != text.length()) throw new IllegalArgumentException("JSON memiliki konten tambahan");
            return value;
        }
        private Object parseValue() {
            char c = text.charAt(index);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (text.startsWith("true", index)) { index += 4; return true; }
            if (text.startsWith("false", index)) { index += 5; return false; }
            if (text.startsWith("null", index)) { index += 4; return null; }
            int start = index;
            while (index < text.length() && "-+0123456789.eE".indexOf(text.charAt(index)) >= 0) index++;
            String number = text.substring(start, index);
            if (number.contains(".") || number.contains("e") || number.contains("E"))
                return Double.parseDouble(number);
            return Long.parseLong(number);
        }
        private Map<String, Object> parseObject() {
            Map<String, Object> object = new LinkedHashMap<>();
            index++; skip();
            if (peek('}')) { index++; return object; }
            while (true) {
                skip();
                String key = parseString();
                skip();
                if (index >= text.length() || text.charAt(index++) != ':')
                    throw new IllegalArgumentException("JSON memerlukan titik dua");
                skip();
                object.put(key, parseValue());
                skip();
                if (peek('}')) { index++; return object; }
                if (index >= text.length() || text.charAt(index++) != ',')
                    throw new IllegalArgumentException("JSON memerlukan koma");
            }
        }
        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            index++; skip();
            if (peek(']')) { index++; return list; }
            while (true) {
                list.add(parseValue());
                skip();
                if (peek(']')) { index++; return list; }
                if (index >= text.length() || text.charAt(index++) != ',')
                    throw new IllegalArgumentException("JSON larik tidak valid");
                skip();
            }
        }
        private String parseString() {
            index++; StringBuilder out = new StringBuilder();
            while (index < text.length()) {
                char c = text.charAt(index++);
                if (c == '"') return out.toString();
                if (c == '\\') {
                    char e = text.charAt(index++);
                    out.append(switch (e) { case '"' -> '"'; case '\\' -> '\\'; case 'n' -> '\n'; case 'r' -> '\r'; case 't' -> '\t'; default -> e; });
                } else out.append(c);
            }
            throw new IllegalArgumentException("String JSON tidak tertutup");
        }
        private boolean peek(char c) { return index < text.length() && text.charAt(index) == c; }
        private void skip() { while (index < text.length() && Character.isWhitespace(text.charAt(index))) index++; }
    }
}
