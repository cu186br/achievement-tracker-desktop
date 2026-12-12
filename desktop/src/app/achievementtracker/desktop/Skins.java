package app.achievementtracker.desktop;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Finds, imports and exports themes. Themes ship inside the program (/themes) and live in the "themes" folder next to your data. */
final class Skins {
    private Skins() { }

    static Path dir;                                   // set at start-up: <data folder>/themes
    static final String CODE = "ATTHEME1:";
    private static List<Skin> cache;

    static synchronized void refresh() { cache = null; }

    /** Every theme that can be chosen: the built-in ones, then yours (yours win when an id is shared). */
    static synchronized List<Skin> all() {
        if (cache != null) return cache;
        Map<String, Skin> m = new LinkedHashMap<>();
        for (String n : builtInNames()) {
            Skin s = loadResource(n);
            if (s != null) { s.builtIn = true; m.put(s.id, s); }
        }
        if (dir != null && Files.isDirectory(dir)) {
            try (java.util.stream.Stream<Path> st = Files.list(dir)) {
                List<Path> files = new ArrayList<>();
                st.forEach(files::add);
                java.util.Collections.sort(files);
                for (Path p : files) {
                    Skin s = loadPath(p);
                    if (s != null) m.put(s.id, s);
                }
            } catch (Exception e) { /* an unreadable folder just shows the built-in themes */ }
        }
        cache = new ArrayList<>(m.values());
        return cache;
    }

    static Skin find(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Skin s : all()) if (s.id.equals(id)) return s;
        return null;
    }

    // ---- reading -----------------------------------------------------------------------------------

    private static List<String> builtInNames() {
        List<String> out = new ArrayList<>();
        try (InputStream in = Skins.class.getResourceAsStream("/themes/index.txt")) {
            if (in != null) for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) if (!l.trim().isEmpty() && !l.startsWith("#")) out.add(l.trim());
        } catch (Exception e) { /* none */ }
        return out;
    }

    private static Skin loadResource(String name) {
        final String base = "/themes/" + name + "/";
        Skin.Source src = path -> {
            try (InputStream in = Skins.class.getResourceAsStream(base + path)) { return in == null ? null : in.readAllBytes(); } catch (Exception e) { return null; }
        };
        byte[] j = src.read("theme.json");
        return j == null ? null : Skin.parse(new String(j, StandardCharsets.UTF_8), src, name);
    }

    static Skin loadPath(Path p) {
        try {
            String n = p.getFileName().toString();
            String lower = n.toLowerCase(java.util.Locale.ROOT);
            if (Files.isDirectory(p)) {
                final Path root = p.toRealPath();
                Skin.Source src = path -> {
                    try { Path f = root.resolve(path).normalize(); return f.startsWith(root) && Files.isRegularFile(f) && Files.size(f) <= Skin.MAX_ASSET ? Files.readAllBytes(f) : null; } catch (Exception e) { return null; }
                };
                byte[] j = src.read("theme.json");
                return j == null ? null : Skin.parse(new String(j, StandardCharsets.UTF_8), src, n);
            }
            if (lower.endsWith(".attheme") || lower.endsWith(".zip")) {
                final Map<String, byte[]> files = unzip(Files.readAllBytes(p));
                Skin.Source src = files::get;
                byte[] j = files.get("theme.json");
                return j == null ? null : Skin.parse(new String(j, StandardCharsets.UTF_8), src, n.replaceFirst("\\.[^.]*$", ""));
            }
            if (lower.endsWith(".json")) {
                if (Files.size(p) > 200_000) return null;
                return Skin.parse(new String(Files.readAllBytes(p), StandardCharsets.UTF_8), path -> null, n.replaceFirst("\\.[^.]*$", ""));
            }
        } catch (Exception e) { /* skip a file that cannot be read */ }
        return null;
    }

    /** Reads a zip into memory without writing anything to disk (so a hostile path inside it cannot escape). */
    static Map<String, byte[]> unzip(byte[] zip) throws java.io.IOException {
        Map<String, byte[]> out = new HashMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory() || out.size() >= 64) continue;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = z.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                    total += n;
                    if (bo.size() > Skin.MAX_ASSET || total > 24L * 1024 * 1024) throw new java.io.IOException("The theme file is too big.");
                }
                out.put(e.getName().replace('\\', '/'), bo.toByteArray());
            }
        }
        return out;
    }

    // ---- importing and exporting -------------------------------------------------------------------

    /** Copies a theme file into the themes folder. Returns the theme, or throws with a plain message. */
    static Skin importFile(Path file) throws java.io.IOException {
        Skin s = loadPath(file);
        if (s == null) throw new java.io.IOException("That is not a theme file (use a .attheme or .json file).");
        if (dir == null) throw new java.io.IOException("There is no themes folder yet.");
        Files.createDirectories(dir);
        String n = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        String ext = n.endsWith(".json") ? ".json" : ".attheme";
        if (Files.isDirectory(file)) throw new java.io.IOException("Pick a .attheme or .json file.");
        Files.copy(file, dir.resolve(s.id + ext), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        refresh();
        return find(s.id);
    }

    /** A theme as one .attheme file: theme.json plus the files it uses. */
    static void export(Skin s, Path out) throws java.io.IOException {
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(out))) {
            z.putNextEntry(new ZipEntry("theme.json"));
            z.write(s.raw.getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            Skin probe = Skin.parse(s.raw, s.source, s.id);       // re-reading lists every file the theme asks for
            for (String f : probe.used) {
                byte[] b = s.source == null ? null : s.source.read(f);
                if (b == null) continue;
                z.putNextEntry(new ZipEntry(f));
                z.write(b);
                z.closeEntry();
            }
        }
    }

    /** A short text for sharing a theme that has no pictures, fonts or sounds, or null when it has some. */
    static String shareCode(Skin s) {
        Skin probe = Skin.parse(s.raw, s.source, s.id);
        if (!probe.used.isEmpty()) return null;
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bo)) { gz.write(compact(s.raw).getBytes(StandardCharsets.UTF_8)); }
            return CODE + Base64.getEncoder().encodeToString(bo.toByteArray());
        } catch (Exception e) { return null; }
    }

    private static String compact(String json) {
        try { return app.achievementtracker.core.Json.write(app.achievementtracker.core.Json.parse(json)); } catch (RuntimeException e) { return json; }
    }

    /** Installs a theme from a share code. */
    static Skin importCode(String code) throws java.io.IOException {
        String c = code == null ? "" : code.trim();
        if (!c.startsWith(CODE)) throw new java.io.IOException("That is not a theme code (it starts with " + CODE + ").");
        byte[] raw;
        try {
            byte[] gz = Base64.getDecoder().decode(c.substring(CODE.length()).replaceAll("\\s+", ""));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (GZIPInputStream in = new GZIPInputStream(new java.io.ByteArrayInputStream(gz))) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); if (bo.size() > 200_000) throw new java.io.IOException("The code is too big."); }
            }
            raw = bo.toByteArray();
        } catch (IllegalArgumentException e) { throw new java.io.IOException("The code is damaged (copy all of it)."); }
        Skin s = Skin.parse(new String(raw, StandardCharsets.UTF_8), path -> null, "shared");
        if (dir == null) throw new java.io.IOException("There is no themes folder yet.");
        Files.createDirectories(dir);
        Files.write(dir.resolve(s.id + ".json"), raw);
        refresh();
        return find(s.id);
    }

    /** A fully commented starting point for theme authors. */
    static String template() {
        try (InputStream in = Skins.class.getResourceAsStream("/themes/template.json")) { return in == null ? "{}" : new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (Exception e) { return "{}"; }
    }
}
