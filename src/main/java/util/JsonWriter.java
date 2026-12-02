package util;

import java.lang.reflect.Array;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/** Penulis JSON sederhana berbasis Java reflection. */
public final class JsonWriter {
    private JsonWriter() {}
    public static String tulis(Object value) {
        if (value == null) return "null";
        if (value instanceof String s) return "\"" + escape(s) + "\"";
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Enum<?> e) return "\"" + escape(e.name()) + "\"";
        if (value instanceof LocalDate d) return "\"" + d + "\"";
        if (value instanceof LocalDateTime d) return "\"" + d + "\"";
        if (value instanceof Map<?, ?> map) {
            StringBuilder out = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) out.append(',');
                first = false;
                out.append(tulis(String.valueOf(entry.getKey()))).append(':').append(tulis(entry.getValue()));
            }
            return out.append('}').toString();
        }
        if (value instanceof Collection<?> list) {
            StringBuilder out = new StringBuilder("[");
            boolean first = true;
            for (Object item : list) {
                if (!first) out.append(',');
                first = false;
                out.append(tulis(item));
            }
            return out.append(']').toString();
        }
        if (value.getClass().isArray()) {
            StringBuilder out = new StringBuilder("[");
            for (int i = 0; i < Array.getLength(value); i++) {
                if (i > 0) out.append(',');
                out.append(tulis(Array.get(value, i)));
            }
            return out.append(']').toString();
        }
        return "\"" + escape(value.toString()) + "\"";
    }
    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
