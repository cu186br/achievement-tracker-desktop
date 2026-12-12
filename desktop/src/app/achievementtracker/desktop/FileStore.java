package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;
import app.achievementtracker.core.MemoryStore;
import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.Store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps everything in memory and in one JSON file on your computer. There is no row or size limit
 * other than your memory and disk. Changes are written by flush(), which the program calls often.
 */
public final class FileStore implements Store {
    private MemoryStore mem = new MemoryStore();
    private final Path file;
    private final Map<Integer, List<Missing>> missingSeen = new java.util.HashMap<>();
    private volatile boolean dirty;

    public FileStore(Path file) throws IOException {
        this.file = file;
        if (Files.exists(file)) loadOrRecover(file);
        else if (Files.exists(tmpOf(file))) loadOrRecover(file);
    }

    /** Set when the data file could not be read and something else was used instead: a short sentence for the person, or "". */
    public String recoveryNote = "";

    private static Path tmpOf(Path f) { return f.resolveSibling(f.getFileName() + ".tmp"); }

    /**
     * A power cut can leave the data file empty or half written. Try the file, then the leftover .tmp copy (a complete
     * save that was never renamed), then the newest backup that reads. A file that cannot be read is kept aside as
     * data.corrupt-*.json, never deleted, and the app starts with whatever could be recovered (or empty).
     */
    private void loadOrRecover(Path f) {
        List<Path> tries = new ArrayList<>();
        if (Files.exists(f)) tries.add(f);
        if (Files.exists(tmpOf(f))) tries.add(tmpOf(f));
        tries.addAll(backups());
        boolean first = true;
        for (Path p : tries) {
            try {
                if (Files.size(p) == 0) throw new IOException("empty");
                mem = new MemoryStore(); prefKeys.clear(); missingSeen.clear();
                load(p);
                if (!first) {
                    quarantine(f);
                    recoveryNote = "Your data file was damaged (probably by a power cut). It was restored from " + p.getFileName() + "; the damaged file was kept as a .corrupt copy.";
                    dirty = true;
                }
                return;
            } catch (IOException | RuntimeException e) { first = false; }
        }
        mem = new MemoryStore(); prefKeys.clear(); missingSeen.clear();
        quarantine(f);
        recoveryNote = "Your data file was damaged and no backup could be read, so the tracker started empty. The damaged file was kept as a .corrupt copy next to it.";
    }

    private void quarantine(Path f) {
        try {
            if (Files.exists(f)) Files.move(f, f.resolveSibling("data.corrupt-" + System.currentTimeMillis() + ".json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { /* leave it */ }
    }

    // ---- Store ----------------------------------------------------------------------------------

    @Override public synchronized List<Game> games() { return mem.games(); }
    @Override public synchronized Game game(int appid) { return mem.game(appid); }
    @Override public synchronized void saveGame(Game g) { mem.saveGame(g); dirty = true; }
    @Override public synchronized void deleteGame(int appid) { mem.deleteGame(appid); missingSeen.remove(appid); dirty = true; }
    @Override public synchronized List<Missing> missing(int appid) { return mem.missing(appid); }
    @Override public synchronized void saveMissing(int appid, List<Missing> list) { mem.saveMissing(appid, list); missingSeen.put(appid, new ArrayList<>(list)); dirty = true; }
    @Override public synchronized String pref(String key, String def) { return mem.pref(key, def); }
    @Override public synchronized void setPref(String key, String value) { mem.setPref(key, value); prefKeys.add(key); dirty = true; }
    @Override public synchronized List<BuyItem> buy() { return mem.buy(); }
    @Override public synchronized void saveBuy(BuyItem item) { mem.saveBuy(item); dirty = true; }
    @Override public synchronized void deleteBuy(int appid) { mem.deleteBuy(appid); dirty = true; }
    @Override public synchronized List<RetroGame> retroGames() { return mem.retroGames(); }
    @Override public synchronized RetroGame retroGame(int id) { return mem.retroGame(id); }
    @Override public synchronized void saveRetro(RetroGame g) { mem.saveRetro(g); dirty = true; }

    // ---- backups --------------------------------------------------------------------------------

    /** The folder the backups go in, next to the data file. */
    /** How many backups are kept; older ones are deleted by themselves. */
    public static final int KEEP = 5;

    /** Deletes backups beyond the newest `keep`. */
    public synchronized void prune(int keep) {
        List<Path> all = backups();
        for (int i = keep; i < all.size(); i++) { try { Files.deleteIfExists(all.get(i)); } catch (IOException e) { /* try again next time */ } }
    }

    public Path backupDir() { return file.toAbsolutePath().getParent().resolve("backups"); }

    /** Saves a dated copy of everything and keeps only the newest 'keep'. Returns the new file. */
    public synchronized Path backup(int keep) throws IOException {
        dirty = true;
        flush();
        Path dir = backupDir();
        Files.createDirectories(dir);
        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS"));
        Path out = dir.resolve("data-" + stamp + ".json");
        Files.copy(file, out, StandardCopyOption.REPLACE_EXISTING);
        List<Path> all = backups();
        for (int i = keep; i < all.size(); i++) Files.deleteIfExists(all.get(i));
        return out;
    }

    /** The backups, newest first. */
    public List<Path> backups() {
        List<Path> out = new ArrayList<>();
        try (java.util.stream.Stream<Path> st = Files.list(backupDir())) {
            st.filter(x -> x.getFileName().toString().endsWith(".json")).forEach(out::add);
        } catch (IOException e) { /* no backups yet */ }
        out.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        return out;
    }

    /** Replaces everything with the contents of a backup (the current data is backed up first). Throws if the file is not readable data. */
    public synchronized void restore(Path from) throws IOException {
        // read it first, so a bad file changes nothing
        Json.map(Json.parse(new String(Files.readAllBytes(from), StandardCharsets.UTF_8)));
        backup(KEEP);
        MemoryStore keep = mem;
        java.util.Set<String> keepKeys = new java.util.LinkedHashSet<>(prefKeys);
        Map<Integer, List<Missing>> keepMissing = new java.util.HashMap<>(missingSeen);
        mem = new MemoryStore();
        prefKeys.clear();
        missingSeen.clear();
        try { load(from); }
        catch (IOException | RuntimeException e) { mem = keep; prefKeys.clear(); prefKeys.addAll(keepKeys); missingSeen.clear(); missingSeen.putAll(keepMissing); throw new IOException("That file could not be read: " + e.getMessage()); }
        dirty = true;
        flush();
    }

    private final java.util.Set<String> prefKeys = new java.util.LinkedHashSet<>();

    // ---- saving and loading ---------------------------------------------------------------------

    /** Writes the file if anything changed since the last write. The old file is replaced only once the new one is complete. */
    public void flush() throws IOException {
        Map<String, Object> root;
        synchronized (this) {                          // only copying the data happens under the lock, so the screens never wait for the disk
            if (!dirty) return;
            root = snapshot();
            dirty = false;
        }
        synchronized (writeLock) {
            try {
                Path dir = file.toAbsolutePath().getParent();
                if (dir != null) Files.createDirectories(dir);
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp.toFile())) {      // forced to disk before the rename, so a power cut cannot leave an empty file
                    out.write(Json.write(root).getBytes(StandardCharsets.UTF_8));
                    out.getFD().sync();
                }
                try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
                catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            } catch (IOException | RuntimeException e) {
                synchronized (this) { dirty = true; }       // try again next time
                throw e;
            }
        }
    }

    private final Object writeLock = new Object();

    private Map<String, Object> snapshot() {
        Map<String, Object> root = new LinkedHashMap<>();
        List<Object> gs = new ArrayList<>();
        for (Game g : mem.games()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("a", g.appid); m.put("n", g.name); m.put("h", g.hours); m.put("lp", g.lastPlayed); m.put("c", g.collected); m.put("t", g.total);
            m.put("ns", g.noStats); m.put("s", g.status); m.put("ca", g.checkedAt); m.put("ch", g.checkedHours); m.put("lu", g.lastUnlock);
            gs.add(m);
        }
        root.put("games", gs);
        List<Object> rs = new ArrayList<>();
        for (RetroGame g : mem.retroGames()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", g.id); m.put("t", g.title); m.put("c", g.console); m.put("i", g.icon); m.put("b", g.banner);
            m.put("tot", g.total); m.put("col", g.collected); m.put("hc", g.hardcore); m.put("p", g.pts); m.put("pt", g.ptsTotal); m.put("ph", g.ptsHc); m.put("pr", g.ptsTrue); m.put("prt", g.ptsTrueTotal);
            m.put("la", g.lastAward); m.put("ca", g.checkedAt); m.put("cc", g.checkedCollected); m.put("ch", g.checkedHardcore);
            rs.add(m);
        }
        root.put("retro", rs);
        Map<String, Object> ms = new LinkedHashMap<>();
        for (Map.Entry<Integer, List<Missing>> e : missingSeen.entrySet()) {
            List<Object> l = new ArrayList<>();
            for (Missing x : e.getValue()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("n", x.name); m.put("d", x.desc); m.put("p", x.pct); m.put("pt", x.points);
                l.add(m);
            }
            ms.put(String.valueOf(e.getKey()), l);
        }
        root.put("missing", ms);
        List<Object> bs = new ArrayList<>();
        for (BuyItem b : mem.buy()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("a", b.appid); m.put("n", b.name); m.put("p", b.priority);
            bs.add(m);
        }
        root.put("buy", bs);
        Map<String, Object> ps = new LinkedHashMap<>();
        for (String k : prefKeys) ps.put(k, mem.pref(k, ""));
        root.put("prefs", ps);
        return root;
    }

    private void load(Path from) throws IOException {
        Map<String, Object> root = Json.map(Json.parse(new String(Files.readAllBytes(from), StandardCharsets.UTF_8)));
        for (Object o : Json.list(root.get("games"))) {
            Map<String, Object> m = Json.map(o);
            Game g = new Game((int) Json.lng(m.get("a"), 0));
            g.name = Json.str(m.get("n"), ""); g.hours = Json.dbl(m.get("h"), 0); g.lastPlayed = Json.lng(m.get("lp"), 0);
            g.collected = (int) Json.lng(m.get("c"), 0); g.total = (int) Json.lng(m.get("t"), 0); g.noStats = Json.bool(m.get("ns"), false);
            g.status = Json.str(m.get("s"), ""); g.checkedAt = Json.lng(m.get("ca"), 0); g.checkedHours = Json.dbl(m.get("ch"), 0); g.lastUnlock = Json.lng(m.get("lu"), 0);
            mem.saveGame(g);
        }
        for (Object o : Json.list(root.get("retro"))) {
            Map<String, Object> m = Json.map(o);
            RetroGame g = new RetroGame((int) Json.lng(m.get("id"), 0));
            g.title = Json.str(m.get("t"), ""); g.console = Json.str(m.get("c"), ""); g.icon = Json.str(m.get("i"), ""); g.banner = Json.str(m.get("b"), "");
            g.total = (int) Json.lng(m.get("tot"), 0); g.collected = (int) Json.lng(m.get("col"), 0); g.hardcore = (int) Json.lng(m.get("hc"), 0);
            g.pts = (int) Json.lng(m.get("p"), -1); g.ptsTotal = (int) Json.lng(m.get("pt"), -1); g.ptsHc = (int) Json.lng(m.get("ph"), -1); g.ptsTrue = (int) Json.lng(m.get("pr"), -1); g.ptsTrueTotal = (int) Json.lng(m.get("prt"), -1);
            g.lastAward = Json.lng(m.get("la"), 0); g.checkedAt = Json.lng(m.get("ca"), 0);
            g.checkedCollected = (int) Json.lng(m.get("cc"), -1); g.checkedHardcore = (int) Json.lng(m.get("ch"), -1);
            mem.saveRetro(g);
        }
        for (Map.Entry<String, Object> e : Json.map(root.get("missing")).entrySet()) {
            List<Missing> l = new ArrayList<>();
            for (Object o : Json.list(e.getValue())) {
                Map<String, Object> m = Json.map(o);
                l.add(new Missing(Json.str(m.get("n"), ""), Json.str(m.get("d"), ""), Json.dbl(m.get("p"), -1), (int) Json.lng(m.get("pt"), 0)));
            }
            int k = Integer.parseInt(e.getKey());
            mem.saveMissing(k, l);
            missingSeen.put(k, l);
        }
        for (Object o : Json.list(root.get("buy"))) {
            Map<String, Object> m = Json.map(o);
            mem.saveBuy(new BuyItem((int) Json.lng(m.get("a"), 0), Json.str(m.get("n"), ""), (int) Json.lng(m.get("p"), 0)));
        }
        for (Map.Entry<String, Object> e : Json.map(root.get("prefs")).entrySet()) { mem.setPref(e.getKey(), Json.str(e.getValue(), "")); prefKeys.add(e.getKey()); }
        dirty = false;
    }
}
