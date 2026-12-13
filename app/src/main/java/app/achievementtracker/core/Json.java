package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A small JSON reader and writer, so the app needs no JSON library. Objects are Maps, arrays are Lists, whole numbers are Longs. */
public final class Json {
    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    private static final Map<String, Object> SHARED = new LinkedHashMap<String, Object>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Object> e) { return size() > 12; }
    };

    /**
     * Like parse, for big saved lists that are read again and again (every card, every tile): the same text is only read once.
     * The result is shared, so it must only be read, never changed.
     */
    public static Object parseShared(String text) {
        if (text == null || text.length() < 200) return parse(text);
        synchronized (SHARED) {
            Object o = SHARED.get(text);
            if (o == null) { o = parse(text); SHARED.put(text, o); }
            return o;
        }
    }

    public static Object parse(String text) {
        Json j = new Json(text == null ? "" : text);
        j.ws();
        Object v = j.value();
        j.ws();
        if (j.i != j.s.length()) throw j.err("Unexpected text");
        return v;
    }

    private IllegalArgumentException err(String m) { return new IllegalArgumentException(m + " at position " + i); }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    /** Reads the next value, whatever type it is, by looking at its first character. */
    private Object value() {
        if (i >= s.length()) throw err("Unexpected end");
        char c = s.charAt(i);
        switch (c) {
            case '{': return object();
            case '[': return array();
            case '"': return string();
            case 't': return lit("true", Boolean.TRUE);
            case 'f': return lit("false", Boolean.FALSE);
            case 'n': return lit("null", null);
            default: return number();
        }
    }

    private Object lit(String word, Object v) {
        if (!s.startsWith(word, i)) throw err("Unexpected text");
        i += word.length();
        return v;
    }

    private Map<String, Object> object() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;
        ws();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (true) {
            ws();
            if (i >= s.length() || s.charAt(i) != '"') throw err("Expected a key");
            String k = string();
            ws();
            if (i >= s.length() || s.charAt(i) != ':') throw err("Expected :");
            i++;
            ws();
            m.put(k, value());
            ws();
            if (i >= s.length()) throw err("Unexpected end");
            char c = s.charAt(i++);
            if (c == '}') return m;
            if (c != ',') throw err("Expected , or }");
        }
    }

    private List<Object> array() {
        List<Object> l = new ArrayList<>();
        i++;
        ws();
        if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
        while (true) {
            ws();
            l.add(value());
            ws();
            if (i >= s.length()) throw err("Unexpected end");
            char c = s.charAt(i++);
            if (c == ']') return l;
            if (c != ',') throw err("Expected , or ]");
        }
    }

    /** Reads a quoted string, turning escapes (backslash n, backslash u plus four digits and so on) into characters. */
    private String string() {
        StringBuilder b = new StringBuilder();
        i++;
        while (true) {
            if (i >= s.length()) throw err("Unterminated string");
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) throw err("Unterminated string");
            char e = s.charAt(i++);
            switch (e) {
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                case 'r': b.append('\r'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'u':
                    if (i + 4 > s.length()) throw err("Bad escape");
                    try { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); } catch (NumberFormatException x) { throw err("Bad escape"); }
                    i += 4;
                    break;
                default: b.append(e);   // \" \\ \/
            }
        }
    }

    private Object number() {
        int st = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (st == i) throw err("Unexpected character");
        String t = s.substring(st, i);
        try {
            if (t.indexOf('.') < 0 && t.indexOf('e') < 0 && t.indexOf('E') < 0) return Long.parseLong(t);
            return Double.parseDouble(t);
        } catch (NumberFormatException x) {
            try { return Double.parseDouble(t); } catch (NumberFormatException y) { throw err("Bad number"); }
        }
    }

    // ---- writing ----
    public static String write(Object o) {
        StringBuilder b = new StringBuilder();
        put(b, o);
        return b.toString();
    }

    /** Writes one value as JSON; numbers that are not finite become null, as JSON has no way to write them. */
    private static void put(StringBuilder b, Object o) {
        if (o == null) b.append("null");
        else if (o instanceof String) quote(b, (String) o);
        else if (o instanceof Boolean) b.append(o.toString());
        else if (o instanceof Double || o instanceof Float) {
            double d = ((Number) o).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) b.append("null");
            else if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
            else b.append(d);
        } else if (o instanceof Number) b.append(o.toString());
        else if (o instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) b.append(',');
                first = false;
                quote(b, String.valueOf(e.getKey()));
                b.append(':');
                put(b, e.getValue());
            }
            b.append('}');
        } else if (o instanceof Iterable) {
            b.append('[');
            boolean first = true;
            for (Object x : (Iterable<?>) o) {
                if (!first) b.append(',');
                first = false;
                put(b, x);
            }
            b.append(']');
        } else quote(b, o.toString());
    }

    private static void quote(StringBuilder b, String t) {
        b.append('"');
        for (int k = 0; k < t.length(); k++) {
            char c = t.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        b.append('"');
    }

    // ---- reading helpers: forgiving, so a missing field never crashes an update ----
    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<String, Object>(); }

    @SuppressWarnings("unchecked")
    public static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : new ArrayList<Object>(); }

    public static boolean bool(Object o, boolean def) { return o instanceof Boolean ? (Boolean) o : def; }
    public static String str(Object o, String def) { return o == null ? def : o.toString(); }

    public static long lng(Object o, long def) {
        if (o instanceof Number) return ((Number) o).longValue();
        if (o instanceof String) { try { return Long.parseLong(((String) o).trim()); } catch (NumberFormatException e) { return def; } }
        if (o instanceof Boolean) return ((Boolean) o) ? 1 : 0;
        return def;
    }

    public static double dbl(Object o, double def) {
        if (o instanceof Number) return ((Number) o).doubleValue();
        if (o instanceof String) { try { return Double.parseDouble(((String) o).trim()); } catch (NumberFormatException e) { return def; } }
        return def;
    }

    /** Follows keys through nested objects: path(x, "response", "games"). */
    public static Object path(Object o, String... keys) {
        Object cur = o;
        for (String k : keys) {
            if (!(cur instanceof Map)) return null;
            cur = ((Map<?, ?>) cur).get(k);
        }
        return cur;
    }
}
