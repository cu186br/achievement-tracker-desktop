package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The theme being made: exactly the contents of a theme.json (nested maps) plus the files it points to.
 * Nothing is invented here: the program's own Skin reads the result, so a theme made here loads in Achievement Tracker as it is.
 */
final class ThemeModel {
    Map<String, Object> root = new LinkedHashMap<>();
    final Map<String, byte[]> files = new LinkedHashMap<>();      // path inside the theme (assets/background.png) -> bytes
    String origin = "";                                            // where it was opened from or last saved to

    ThemeModel() { root.put("format", 1L); root.put("name", "My theme"); }

    // ---- reading and writing single values by a dotted path ("shape.radius") --------------------------------

    Object get(String path) {
        Object o = root;
        for (String k : path.split("\\.")) { if (!(o instanceof Map)) return null; o = ((Map<?, ?>) o).get(k); }
        return o;
    }
    String str(String path, String def) { Object o = get(path); return o == null ? def : o.toString(); }
    double num(String path, double def) { Object o = get(path); return o instanceof Number ? ((Number) o).doubleValue() : def; }
    boolean bool(String path, boolean def) { Object o = get(path); return o instanceof Boolean ? (Boolean) o : def; }
    boolean has(String path) { return get(path) != null; }

    /** Sets a value; null or "" removes it (and any group left empty), so a theme only says what differs from the built-in look. */
    @SuppressWarnings("unchecked")
    void set(String path, Object v) {
        String[] k = path.split("\\.");
        List<Map<String, Object>> chain = new ArrayList<>();
        Map<String, Object> m = root;
        chain.add(m);
        for (int i = 0; i < k.length - 1; i++) {
            Object n = m.get(k[i]);
            if (!(n instanceof Map)) { if (v == null || "".equals(v)) { prune(chain, k); return; } n = new LinkedHashMap<String, Object>(); m.put(k[i], n); }
            m = (Map<String, Object>) n;
            chain.add(m);
        }
        if (v == null || "".equals(v)) m.remove(k[k.length - 1]); else m.put(k[k.length - 1], v);
        prune(chain, k);
    }

    private void prune(List<Map<String, Object>> chain, String[] k) {
        for (int i = chain.size() - 1; i >= 1; i--) if (chain.get(i).isEmpty()) chain.get(i - 1).remove(k[i - 1]);
    }

    String name() { return str("name", "My theme"); }
    String id() {
        String id = str("id", "");
        if (id.isEmpty()) id = name();
        id = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return id.isEmpty() ? "my-theme" : id;
    }

    // ---- the program's own reading of it ----------------------------------------------------------------------

    String json() { return pretty(root, 0) + "\n"; }

    Skin skin() { return Skin.parse(json(), files::get, id()); }

    static String pretty(Object o, int d) {
        String in = "  ".repeat(d + 1), out = "  ".repeat(d);
        if (o instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) o;
            if (m.isEmpty()) return "{}";
            StringBuilder b = new StringBuilder("{\n");
            int i = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) b.append(in).append(Json.write(e.getKey().toString())).append(": ").append(pretty(e.getValue(), d + 1)).append(++i < m.size() ? ",\n" : "\n");
            return b.append(out).append("}").toString();
        }
        if (o instanceof List) {
            List<?> l = (List<?>) o;
            boolean flat = true;
            for (Object x : l) if (x instanceof Map || x instanceof List) flat = false;
            if (flat) return Json.write(o);
            StringBuilder b = new StringBuilder("[\n");
            for (int i = 0; i < l.size(); i++) b.append(in).append(pretty(l.get(i), d + 1)).append(i + 1 < l.size() ? ",\n" : "\n");
            return b.append(out).append("]").toString();
        }
        return Json.write(o);
    }

    // ---- loading ---------------------------------------------------------------------------------------------

    static ThemeModel fromJson(String json, Map<String, byte[]> files) {
        ThemeModel t = new ThemeModel();
        Object r = Json.parse(json);
        if (!(r instanceof Map)) throw new IllegalArgumentException("That is not a theme (the file must hold one object).");
        t.root = Json.map(r);
        if (files != null) t.files.putAll(files);
        return t;
    }

    /** A .attheme (or .zip), a .json file or a theme folder. */
    static ThemeModel open(Path p) throws java.io.IOException {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        ThemeModel t;
        if (Files.isDirectory(p)) {
            Map<String, byte[]> f = new LinkedHashMap<>();
            Path root = p.toRealPath();
            try (java.util.stream.Stream<Path> st = Files.walk(root, 4)) {
                for (Path q : (Iterable<Path>) st::iterator) {
                    if (!Files.isRegularFile(q) || Files.size(q) > Skin.MAX_ASSET || f.size() >= 64) continue;
                    f.put(root.relativize(q).toString().replace('\\', '/'), Files.readAllBytes(q));
                }
            }
            byte[] j = f.remove("theme.json");
            if (j == null) throw new java.io.IOException("That folder has no theme.json.");
            t = fromJson(new String(j, StandardCharsets.UTF_8), f);
        } else if (n.endsWith(".attheme") || n.endsWith(".zip")) {
            Map<String, byte[]> f = Skins.unzip(Files.readAllBytes(p));
            byte[] j = f.remove("theme.json");
            if (j == null) throw new java.io.IOException("That file has no theme.json inside.");
            t = fromJson(new String(j, StandardCharsets.UTF_8), f);
        } else {
            if (Files.size(p) > 200_000) throw new java.io.IOException("That file is too big for a theme.");
            t = fromJson(new String(Files.readAllBytes(p), StandardCharsets.UTF_8), null);
        }
        t.origin = p.toString();
        return t;
    }

    /** A theme the program ships with, copied so it can be changed (its pictures and sounds come along). */
    static ThemeModel fromBuiltIn(Skin s) {
        ThemeModel t = fromJson(s.raw, null);
        Skin probe = Skin.parse(s.raw, s.source, s.id);
        for (String f : probe.used) { byte[] b = s.source == null ? null : s.source.read(f); if (b != null) t.files.put(f, b); }
        t.set("id", t.id() + "-copy");
        t.set("name", s.name + " (copy)");
        return t;
    }

    static ThemeModel fromCode(String code) throws java.io.IOException {
        String c = code == null ? "" : code.trim();
        if (!c.startsWith(Skins.CODE)) throw new java.io.IOException("That is not a theme code (it starts with " + Skins.CODE + ").");
        try {
            byte[] gz = Base64.getDecoder().decode(c.substring(Skins.CODE.length()).replaceAll("\\s+", ""));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (GZIPInputStream in = new GZIPInputStream(new java.io.ByteArrayInputStream(gz))) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); if (bo.size() > 200_000) throw new java.io.IOException("The code is too big."); }
            }
            return fromJson(new String(bo.toByteArray(), StandardCharsets.UTF_8), null);
        } catch (IllegalArgumentException e) { throw new java.io.IOException("The code is damaged (copy all of it)."); }
    }

    // ---- saving ----------------------------------------------------------------------------------------------

    /** The files the theme really uses (a picture that was replaced is not written out). */
    Map<String, byte[]> usedFiles() {
        Skin probe = skin();
        Map<String, byte[]> out = new LinkedHashMap<>();
        for (String f : probe.used) { byte[] b = files.get(f); if (b != null) out.put(f, b); }
        return out;
    }

    void saveFolder(Path dir) throws java.io.IOException {
        Files.createDirectories(dir);
        Files.write(dir.resolve("theme.json"), json().getBytes(StandardCharsets.UTF_8));
        for (Map.Entry<String, byte[]> e : usedFiles().entrySet()) {
            Path f = dir.resolve(e.getKey()).normalize();
            if (!f.startsWith(dir.normalize())) continue;
            Files.createDirectories(f.getParent());
            Files.write(f, e.getValue());
        }
    }

    void saveJson(Path file) throws java.io.IOException { Files.write(file, json().getBytes(StandardCharsets.UTF_8)); }

    void savePackage(Path file) throws java.io.IOException {
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(file))) {
            z.putNextEntry(new ZipEntry("theme.json"));
            z.write(json().getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            for (Map.Entry<String, byte[]> e : usedFiles().entrySet()) { z.putNextEntry(new ZipEntry(e.getKey())); z.write(e.getValue()); z.closeEntry(); }
        }
    }

    /** One line of text for sharing, or null when the theme uses pictures, fonts or sounds (those need a package). */
    String shareCode() { return Skins.shareCode(skin()); }
}
