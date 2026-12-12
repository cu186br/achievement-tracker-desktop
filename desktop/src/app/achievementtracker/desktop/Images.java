package app.achievementtracker.desktop;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Game banners from Steam and RetroAchievements. Pictures are downloaded in the background, kept in
 * ~/.achievement-tracker/images so they only download once, and the window redraws when one arrives.
 */
final class Images {
    private Images() { }

    private static final Path DIR = Paths.get(System.getProperty("user.home"), ".achievement-tracker", "images");
    /** Pictures somebody is looking at (priority 0) go before ones loaded ahead of time (priority 1); workers run below the UI thread's priority. */
    private static final class Job implements Runnable, Comparable<Job> {
        final int prio; final long seq; final Runnable body; final java.util.concurrent.atomic.AtomicBoolean taken;
        Job(int prio, Runnable body, java.util.concurrent.atomic.AtomicBoolean taken) { this.prio = prio; this.seq = SEQ.incrementAndGet(); this.body = body; this.taken = taken; }
        public void run() { if (taken.compareAndSet(false, true)) body.run(); }
        public int compareTo(Job o) { return prio != o.prio ? Integer.compare(prio, o.prio) : Long.compare(seq, o.seq); }
    }
    private static final java.util.concurrent.atomic.AtomicLong SEQ = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.ThreadPoolExecutor POOL = new java.util.concurrent.ThreadPoolExecutor(2, 2, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
            new java.util.concurrent.PriorityBlockingQueue<Runnable>(), r -> { Thread t = new Thread(r, "images"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
    private static final Map<String, Job> WAITING = new HashMap<>();

    private static void submit(String url, int prio, Runnable body) {
        java.util.concurrent.atomic.AtomicBoolean taken = new java.util.concurrent.atomic.AtomicBoolean();
        Job j = new Job(prio, body, taken);
        if (url != null) synchronized (WAITING) { WAITING.put(url, j); }
        POOL.execute(j);
    }

    /** A picture that was queued for later is wanted on screen now: move it to the front. */
    private static void bump(String url) {
        Job j;
        synchronized (WAITING) { j = WAITING.get(url); if (j == null || j.prio == 0 || j.taken.get()) return; }
        Job f = new Job(0, j.body, j.taken);
        synchronized (WAITING) { WAITING.put(url, f); }
        POOL.execute(f);
    }
    // pictures kept decoded in memory, so scrolling never reloads them (never more than an eighth of what Java may use)
    private static final long BUDGET = Math.min(192L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8);
    private static final int MAX_W = 520;                         // pictures are shrunk to this once, so drawing them is cheap
    private static long used;
    private static final Map<String, BufferedImage> MEM = new LinkedHashMap<>(64, 0.75f, true);

    /** Drops every decoded picture (they are loaded again from the disk when they are next drawn) and says how many bytes were let go. */
    static synchronized long trim() { long was = used; MEM.clear(); used = 0; return was; }

    static synchronized String describe() { return MEM.size() + " pictures, " + (used / (1024 * 1024)) + " MB of " + (BUDGET / (1024 * 1024)) + " MB"; }

    private static synchronized BufferedImage mem(String url) { return MEM.get(url); }

    private static synchronized void keep(String url, BufferedImage b) {
        BufferedImage old = MEM.put(url, b);
        if (old != null) used -= size(old);
        used += size(b);
        java.util.Iterator<Map.Entry<String, BufferedImage>> it = MEM.entrySet().iterator();
        while (used > BUDGET && it.hasNext()) {
            Map.Entry<String, BufferedImage> e = it.next();
            if (e.getValue() == b) continue;
            used -= size(e.getValue());
            it.remove();
        }
    }

    private static long size(BufferedImage b) { return (long) b.getWidth() * b.getHeight() * 4; }

    /** Shrinks a big picture once (in halving steps so it stays smooth) and converts it to the screen's fast format. */
    private static BufferedImage prepare(BufferedImage in) {
        BufferedImage b = in;
        while (b.getWidth() > MAX_W * 2) b = scale(b, b.getWidth() / 2, b.getHeight() / 2);
        if (b.getWidth() > MAX_W) b = scale(b, MAX_W, Math.max(1, Math.round(b.getHeight() * (MAX_W / (float) b.getWidth()))));
        if (b == in) b = scale(b, b.getWidth(), b.getHeight());
        return b;
    }

    private static BufferedImage scale(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        java.awt.Graphics2D g = out.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** Starts loading pictures nobody has asked to draw yet, so they are ready before you scroll to them. */
    static void prefetch(java.util.Collection<String> urls) {
        for (String u : urls) load(u, null, 1);
    }

    private static final Set<String> LOADING = Collections.synchronizedSet(new HashSet<String>());
    private static final Set<String> FAILED = Collections.synchronizedSet(new HashSet<String>());

    /** The picture if it is ready; otherwise starts loading it and returns null. `then` runs on a background thread when it arrives. */
    static BufferedImage get(String url, Runnable then) { return load(url, then, 0); }

    private static final Map<String, java.util.List<Runnable>> THEN = new HashMap<>();

    /** Starts loading a picture in the background (or joins a load already running) and returns it at once if it is cached; prio 0 jumps the queue. */
    private static BufferedImage load(String url, Runnable then, int prio) {
        if (url == null || url.isEmpty() || FAILED.contains(url)) return null;
        BufferedImage img = mem(url);
        if (img != null) return img;
        if (!LOADING.add(url)) {
            if (then != null) synchronized (THEN) { java.util.List<Runnable> l = THEN.get(url); if (l != null) l.add(then); }
            if (prio == 0) bump(url);
            return null;
        }
        synchronized (THEN) { java.util.List<Runnable> l = new java.util.ArrayList<>(); if (then != null) l.add(then); THEN.put(url, l); }
        submit(url, prio, () -> {
            try {
                BufferedImage b = load(url);
                if (b != null) keep(url, b); else FAILED.add(url);
            } catch (Exception e) {
                FAILED.add(url);        // not retried until the program restarts
            } finally {
                LOADING.remove(url);
                synchronized (WAITING) { WAITING.remove(url); }
                java.util.List<Runnable> l;
                synchronized (THEN) { l = THEN.remove(url); }
                if (l != null) for (Runnable r : l) r.run();     // so the next picture on the list gets its turn
            }
        });
        return null;
    }

    private static final Map<String, String> STORE_HEADER = Collections.synchronizedMap(new HashMap<String, String>());
    private static final Set<String> ASKED = Collections.synchronizedSet(new HashSet<String>());

    /**
     * The first of these pictures that can be had. A picture that does not exist is skipped, and when every address fails
     * for a Steam game, the store's own page data is asked once for the real header address.
     */
    /** True when asking again will not bring a picture (it failed, or there is nothing to ask for), so a card drawn without it is final. */
    static boolean settled(String url) { return url == null || url.isEmpty() || FAILED.contains(url); }

    static boolean settledFirst(String[] urls, int appid) {
        for (String u : urls) if (!FAILED.contains(u)) return false;
        if (appid <= 0) return true;
        String found = STORE_HEADER.get(String.valueOf(appid));
        return found != null && (found.isEmpty() || FAILED.contains(found));
    }

    /** Returns the first of several pictures that can be loaded; falls back to the store page header for appid when none work. */
    static BufferedImage first(String[] urls, int appid, Runnable then) {
        for (String u : urls) {
            if (FAILED.contains(u)) continue;
            return get(u, then);
        }
        if (appid <= 0) return null;
        String key = String.valueOf(appid), found = STORE_HEADER.get(key);
        if (found != null) return found.isEmpty() ? null : get(found, then);
        if (ASKED.add(key)) submit(null, 0, () -> {
            String hdr = "";
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://store.steampowered.com/api/appdetails?appids=" + appid + "&filters=basic").openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", "AchievementTracker-Desktop/1.0");
                if (c.getResponseCode() == 200) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    try (InputStream in = c.getInputStream()) { byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) out.write(b, 0, n); }
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"header_image\"\\s*:\\s*\"([^\"]+)\"").matcher(out.toString("UTF-8"));
                    if (m.find()) hdr = m.group(1).replace("\\/", "/").replace("\\u0026", "&");
                }
                c.disconnect();
            } catch (Exception e) { /* nothing more to try */ }
            STORE_HEADER.put(key, hdr);
            if (then != null) then.run();
        });
        return null;
    }

    /** A showcase or banner picture: a Steam game's goes through the fallbacks (other sizes, then the store's own address), anything else loads as it is. */
    static BufferedImage banner(String url, Runnable then) {
        if (url == null || url.isEmpty()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/steam/apps/(\\d+)/").matcher(url);
        if (m.find()) { int appid = Integer.parseInt(m.group(1)); return first(app.achievementtracker.core.SteamClient.bannerUrls(appid), appid, then); }
        return get(url, then);
    }

    /** Loads a picture now and waits for it (used when saving the profile picture). Returns null if it can't be had. */
    static BufferedImage await(String url) {
        if (url == null || url.isEmpty() || FAILED.contains(url)) return null;
        BufferedImage b = mem(url);
        if (b != null) return b;
        try {
            b = load(url);
            if (b != null) keep(url, b); else FAILED.add(url);
            return b;
        } catch (Exception e) { FAILED.add(url); return null; }
    }

    /** Only what is already loaded (used when drawing a picture to save). */
    static BufferedImage cached(String url) { return url == null ? null : mem(url); }

    /** Like get(), but a picture already saved on disk is read right now (for small ones such as the profile picture), so it never shows grey first. */
    static BufferedImage getSaved(String url, Runnable then) {
        if (url == null || url.isEmpty()) return null;
        BufferedImage img = mem(url);
        if (img != null) return img;
        try {
            File f = DIR.resolve(name(url)).toFile();
            if (f.isFile() && f.length() > 0) {
                BufferedImage b = ImageIO.read(f);
                if (b != null) { b = prepare(b); keep(url, b); return b; }
            }
        } catch (Exception e) { /* fall back to the normal load */ }
        return get(url, then);
    }

    /** Reads one picture from the disk cache, or downloads it and saves it there. */
    private static BufferedImage load(String url) throws Exception {
        File f = DIR.resolve(name(url)).toFile();
        if (f.isFile() && f.length() > 0) {
            BufferedImage b = ImageIO.read(f);
            if (b != null) return prepare(b);
        }
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", "AchievementTracker-Desktop/1.0");
            if (c.getResponseCode() != 200) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            byte[] data = out.toByteArray();
            BufferedImage b = ImageIO.read(new ByteArrayInputStream(data));
            if (b == null) return null;
            try { Files.createDirectories(DIR); Files.write(f.toPath(), data); } catch (Exception e) { /* the cache is optional */ }
            return prepare(b);
        } finally { c.disconnect(); }
    }

    private static String name(String url) throws Exception {
        byte[] h = MessageDigest.getInstance("SHA-1").digest(url.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte x : h) sb.append(String.format("%02x", x));
        return sb.append(".img").toString();
    }

    /** Scales and crops to fill w x h (like CSS "cover"). */
    static void cover(java.awt.Graphics2D g, BufferedImage img, int x, int y, int w, int h) {
        double s = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight());
        int sw = (int) Math.ceil(w / s), sh = (int) Math.ceil(h / s);
        int sx = (img.getWidth() - sw) / 2, sy = (img.getHeight() - sh) / 2;
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, x, y, x + w, y + h, sx, sy, sx + sw, sy + sh, null);
    }
}
