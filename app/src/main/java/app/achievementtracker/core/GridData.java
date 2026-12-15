package app.achievementtracker.core;

import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The table view: your games as rows and columns, kept in the app's own database
 * so there is no row or cell limit. Sorting, searching, totals and CSV export all live here.
 */
public final class GridData {
    public static final int STR = 0, INT = 1, DEC = 2, PCT = 3, DATE = 4, MONEY = 5;

    public static final class Col {
        public final String id, title;
        public final int kind, widthDp;
        public String prefix = "";       // shown before a money amount, like "CAD "
        Col(String id, String title, int kind, int widthDp) { this.id = id; this.title = title; this.kind = kind; this.widthDp = widthDp; }
    }

    public static final class Row {
        public final int key;            // appid, retro id, or buy appid
        public final Object[] v;         // String, Double or null (blank)
        Row(int key, Object[] v) { this.key = key; this.v = v; }
    }

    public final String kind;            // steam | retro | buy
    public final List<Col> cols;
    public final List<Row> rows;

    private GridData(String kind, List<Col> cols, List<Row> rows) { this.kind = kind; this.cols = cols; this.rows = rows; }

    private static List<Col> cols(Object... spec) {
        List<Col> out = new ArrayList<>();
        for (int i = 0; i < spec.length; i += 4) out.add(new Col((String) spec[i], (String) spec[i + 1], (Integer) spec[i + 2], (Integer) spec[i + 3]));
        return out;
    }

    private static Double d(double x) { return Double.isNaN(x) ? null : x; }

    private static Double pct(int a, int b) { return b > 0 ? Double.valueOf(a * 100.0 / b) : null; }

    private static Double date(long sec) { return sec > 0 ? Double.valueOf(sec) : null; }

    public static GridData steam(List<Game> games, long nowSec, int idleDays) { return steam(games, nowSec, idleDays, null); }

    /** With a store, a last column counts each game's achievement sets (blank for a game without any), so the list can be sorted by it. */
    public static GridData steam(List<Game> games, long nowSec, int idleDays, Store store) {
        List<Row> rows = new ArrayList<>();
        for (Game g : games) {
            boolean has = g.total > 0;
            int sets = store == null ? 0 : Sets.forGame(store, g.appid).size();
            List<Object> v = new ArrayList<>(java.util.Arrays.asList(g.name, g.effectiveStatus(nowSec, idleDays), g.hours,
                has ? Double.valueOf(g.collected) : null, has ? Double.valueOf(g.total) : null, has ? pct(g.collected, g.total) : null,
                has ? Double.valueOf(g.total - g.collected) : null, date(g.lastPlayed), date(g.lastUnlock)));
            if (store != null) v.add(sets > 0 ? Double.valueOf(sets) : null);
            rows.add(new Row(g.appid, v.toArray()));
        }
        List<Col> cs = cols("name", "Game", STR, 190, "status", "Status", STR, 96, "hours", "Hours", DEC, 70, "got", "Collected", INT, 90,
            "total", "Total", INT, 70, "pct", "Done", PCT, 70, "left", "Left", INT, 64, "played", "Last played", DATE, 100, "unlock", "Last unlock", DATE, 100);
        if (store != null) cs.add(new Col("sets", "Sets", INT, 64));
        return new GridData("steam", cs, rows);
    }

    public static GridData retro(List<RetroGame> games) { return retro(games, false); }

    /** With hardcore set, the Done column counts only the achievements earned in hardcore mode. */
    public static GridData retro(List<RetroGame> games, boolean hc) {
        List<Row> rows = new ArrayList<>();
        for (RetroGame g : games) {
            rows.add(new Row(g.id, new Object[]{g.title, g.console.isEmpty() ? null : g.console, Double.valueOf(g.collected), Double.valueOf(g.hardcore), Double.valueOf(g.total),
                g.total > 0 ? pct(hc ? g.hardcore : g.collected, g.total) : null, g.ptsHc >= 0 ? Double.valueOf(g.ptsHc) : null, g.pts >= 0 ? Double.valueOf(g.pts - Math.max(0, g.ptsHc)) : null, g.ptsTrue >= 0 ? Double.valueOf(g.ptsTrue) : null, g.ptsTotal > 0 ? Double.valueOf(g.ptsTotal) : null, date(g.lastAward)}));
        }
        return new GridData("retro", cols("name", "Game", STR, 190, "console", "Console", STR, 120, "got", "Collected", INT, 90, "hc", "Hardcore", INT, 90,
            "total", "Total", INT, 70, "pct", hc ? "Done (hardcore)" : "Done", PCT, 70, "ptsHc", "Hardcore pts", INT, 96, "ptsSc", "Softcore pts", INT, 92, "ptsTrue", "RetroPoints", INT, 90, "ptsTotal", "Possible pts", INT, 92, "award", "Last award", DATE, 100), rows);
    }

    public static GridData buy(List<BuyItem> items) {
        List<Row> rows = new ArrayList<>();
        for (BuyItem b : items) rows.add(new Row(b.appid, new Object[]{Double.valueOf(b.priority), b.name, b.appid > 0 ? Double.valueOf(b.appid) : null}));
        return new GridData("buy", cols("prio", "#", INT, 48, "name", "Game", STR, 220, "appid", "AppID", INT, 90), rows);
    }

    /** The buy list without the hidden games, or only the hidden games (marked) when showHidden is set. */
    public static GridData buy(List<BuyItem> items, java.util.Map<Integer, Prices.Info> prices, java.util.Set<Integer> hidden, boolean showHidden) {
        List<BuyItem> shown = new ArrayList<>();
        for (BuyItem b : items) {
            if (!hidden.contains(b.appid)) { if (!showHidden) shown.add(b); continue; }
            if (showHidden) { BuyItem h = new BuyItem(b.appid, b.name + "  (hidden)", b.priority); shown.add(h); }
        }
        return buy(shown, prices);
    }

    /** The buy list with the prices from the Steam Store: price now, percent off, and the lowest price seen. */
    public static GridData buy(List<BuyItem> items, java.util.Map<Integer, Prices.Info> prices) {
        List<Row> rows = new ArrayList<>();
        for (BuyItem b : items) {
            Prices.Info p = prices.get(b.appid);
            boolean k = p != null && p.known();
            rows.add(new Row(b.appid, new Object[]{Double.valueOf(b.priority), b.name, b.appid > 0 ? Double.valueOf(b.appid) : null,
                k ? Double.valueOf(p.price()) : null, k ? Double.valueOf(p.disc) : null, k && p.low >= 0 ? Double.valueOf(p.low / 100.0) : null}));
        }
        List<Col> cs = cols("prio", "#", INT, 48, "name", "Game", STR, 220, "appid", "AppID", INT, 90,
            "price", "Price", MONEY, 90, "disc", "Discount", PCT, 80, "low", "Lowest seen", MONEY, 100);
        String cur = "";
        for (Prices.Info p : prices.values()) if (p != null && p.known() && !p.currency.isEmpty()) { cur = p.currency; break; }
        if (!cur.isEmpty()) for (Col c : cs) if (c.kind == MONEY) c.prefix = cur + " ";        // the store country's currency, like on the cards
        return new GridData("buy", cs, rows);
    }

    // ---- sorting and searching -----------------------------------------------------------------

    /** The rows sorted by one column. Blank cells always go last; rows that tie are in alphabetical order by name. */
    public GridData sorted(final int col, final boolean asc) {
        List<Row> out = new ArrayList<>(rows);
        final String id = cols.get(col).id;
        final int ti = indexOf("total");
        final int ni = indexOf("name");
        final boolean share = (id.equals("got") || id.equals("hc")) && ti >= 0;       // Collected and Hardcore sort by how much of the game is done, not by the bare count
        Collections.sort(out, new Comparator<Row>() {
            private Object key(Row r) {
                Object v = r.v[col], t = r.v[ti < 0 ? 0 : ti];
                if (!share) return v;
                if (!(v instanceof Double) || !(t instanceof Double) || (Double) t <= 0) return null;
                return Double.valueOf((Double) v / (Double) t);
            }
            private int byName(Row a, Row b) {                // rows that tie are put in alphabetical order, whichever way the sort runs
                if (ni < 0 || ni == col) return 0;
                Object p = a.v[ni], q = b.v[ni];
                if (p == null || q == null) return p == q ? 0 : (p == null ? 1 : -1);
                return fold(p.toString()).compareTo(fold(q.toString()));
            }
            @Override public int compare(Row a, Row b) {
                Object x = key(a), y = key(b);
                if (x == null || y == null) return x == y ? byName(a, b) : (x == null ? 1 : -1);
                int c = (x instanceof Double && y instanceof Double) ? Double.compare((Double) x, (Double) y) : x.toString().compareToIgnoreCase(y.toString());
                if (c == 0 && share && a.v[col] instanceof Double && b.v[col] instanceof Double) c = Double.compare((Double) a.v[col], (Double) b.v[col]);     // same share: more achievements first
                if (c == 0) return byName(a, b);
                return asc ? c : -c;
            }
        });
        return new GridData(kind, cols, out);
    }

    /** Lower case with accents removed, so "Pokemon" finds "Pok\u00e9mon". */
    public static String fold(String t) {
        if (t == null) return "";
        String n = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    /** Rows with the text in any cell; for Steam an optional exact status ("" or "All" keeps every status). */
    public GridData filtered(String query, String status) {
        String q = query == null ? "" : fold(query.trim());
        boolean byStatus = kind.equals("steam") && status != null && !status.isEmpty() && !status.equalsIgnoreCase("All");
        List<Row> out = new ArrayList<>();
        for (Row r : rows) {
            if (byStatus && !status.equalsIgnoreCase(String.valueOf(r.v[1]))) continue;
            if (!q.isEmpty()) {
                boolean hit = false;
                for (int c = 0; c < cols.size() && !hit; c++) hit = fold(text(r, c)).contains(q);
                if (!hit) continue;
            }
            out.add(r);
        }
        return new GridData(kind, cols, out);
    }

    /** The same rows with the pinned ones first (everything else keeps its order). */
    public GridData pinnedFirst(java.util.Set<Integer> pins) {
        if (pins == null || pins.isEmpty()) return this;
        List<Row> a = new ArrayList<>(), b = new ArrayList<>();
        for (Row r : rows) (pins.contains(r.key) ? a : b).add(r);
        a.addAll(b);
        return new GridData(kind, cols, a);
    }

    /** Only the rows whose key is in the set. */
    /** Without the games that have no achievements (no total, or a total of 0). Other kinds of list are returned as they are. */
    public GridData withAchievements() {
        int ti = indexOf("total");
        if (ti < 0) return this;
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.v[ti] instanceof Double && (Double) r.v[ti] > 0) out.add(r);
        return new GridData(kind, cols, out);
    }

    /** Without the games that are finished (100%). */
    public GridData withoutCompleted() {
        int pi = indexOf("pct");
        if (pi < 0) return this;
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (!(r.v[pi] instanceof Double && (Double) r.v[pi] >= 99.995)) out.add(r);
        return new GridData(kind, cols, out);
    }

    /** Without the hidden games, or only the hidden games (their name marked) when showHidden is set. */
    public GridData withoutHidden(java.util.Set<Integer> hidden, boolean showHidden) {
        if (hidden.isEmpty() && !showHidden) return this;
        int ni = indexOf("name");
        List<Row> out = new ArrayList<>();
        for (Row r : rows) {
            if (!hidden.contains(r.key)) { if (!showHidden) out.add(r); continue; }       // showHidden: only the hidden games
            if (!showHidden) continue;
            Object[] v = r.v.clone();
            if (ni >= 0 && v[ni] instanceof String) v[ni] = v[ni] + "  (hidden)";
            out.add(new Row(r.key, v));
        }
        return new GridData(kind, cols, out);
    }

    /** The different non-blank text values in a column, in alphabetical order (for example every console you have games on). */
    public List<String> distinct(String colId) {
        int c = -1;
        for (int i = 0; i < cols.size(); i++) if (cols.get(i).id.equals(colId)) c = i;
        java.util.TreeMap<String, String> seen = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (c >= 0) for (Row r : rows) if (r.v[c] instanceof String && !((String) r.v[c]).trim().isEmpty()) seen.putIfAbsent(((String) r.v[c]).trim(), ((String) r.v[c]).trim());
        return new ArrayList<>(seen.values());
    }

    /** Only the rows whose text in this column is the given value; a blank value keeps every row. */
    public GridData withValue(String colId, String value) {
        if (value == null || value.isEmpty()) return this;
        int c = -1;
        for (int i = 0; i < cols.size(); i++) if (cols.get(i).id.equals(colId)) c = i;
        if (c < 0) return this;
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.v[c] instanceof String && ((String) r.v[c]).trim().equalsIgnoreCase(value)) out.add(r);
        return new GridData(kind, cols, out);
    }

    public GridData onlyKeys(java.util.Set<Integer> keys) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (keys.contains(r.key)) out.add(r);
        return new GridData(kind, cols, out);
    }

    // ---- showing --------------------------------------------------------------------------------

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    /** yyyy-mm-dd (UTC) from a unix time. */
    public static String day(long sec) {
        long z = Math.floorDiv(sec, 86400L) + 719468;
        long era = Math.floorDiv(z, 146097L);
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        int dd = (int) (doy - (153 * mp + 2) / 5 + 1);
        int m = (int) (mp < 10 ? mp + 3 : mp - 9);
        if (m <= 2) y++;
        return y + "-" + two(m) + "-" + two(dd);
    }

    private static String whole(double x) { return String.format(Locale.US, "%,d", Math.round(x)); }

    /** What a cell shows. */
    public String text(Row r, int c) {
        Object o = r.v[c];
        if (o == null) return "";
        if (!(o instanceof Double)) return o.toString();
        double x = (Double) o;
        switch (cols.get(c).kind) {
            case DEC: return String.format(Locale.US, "%,.1f", x);
            case MONEY: return cols.get(c).prefix + String.format(Locale.US, "%,.2f", x);
            case PCT: return Math.round(x) + "%";
            case DATE: return day((long) x);
            default: return cols.get(c).id.equals("appid") ? String.valueOf(Math.round(x)) : whole(x);
        }
    }

    /** The bottom row: counts and sums, the totals row. */
    public String[] totals() {
        String[] t = new String[cols.size()];
        java.util.Arrays.fill(t, "");
        double[] sum = new double[cols.size()];
        for (Row r : rows) for (int c = 0; c < cols.size(); c++) if (r.v[c] instanceof Double) sum[c] += (Double) r.v[c];
        int nameCol = cols.get(0).id.equals("prio") ? 1 : 0;
        t[nameCol] = rows.size() + (rows.size() == 1 ? " game" : " games");
        for (int c = 0; c < cols.size(); c++) {
            String id = cols.get(c).id;
            if (id.equals("hours")) t[c] = String.format(Locale.US, "%,.1f", sum[c]);
            else if (id.equals("got") || id.equals("total") || id.equals("left") || id.equals("hc") || id.equals("pts") || id.equals("ptsSc") || id.equals("ptsHc") || id.equals("ptsTrue") || id.equals("ptsTotal")) t[c] = whole(sum[c]);
        }
        int gi = indexOf("got"), ti = indexOf("total"), pi = indexOf("pct");
        if (gi >= 0 && ti >= 0 && pi >= 0) {
            double done = 0, tot = 0;
            for (Row r : rows) if (r.v[ti] instanceof Double) { tot += (Double) r.v[ti]; done += r.v[gi] instanceof Double ? (Double) r.v[gi] : 0; }
            if (tot > 0) t[pi] = Math.round(done * 100 / tot) + "%";
        }
        return t;
    }

    public int indexOf(String id) {
        for (int i = 0; i < cols.size(); i++) if (cols.get(i).id.equals(id)) return i;
        return -1;
    }

    // ---- export ---------------------------------------------------------------------------------

    private static String csvCell(String s) {
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    /** All rows as CSV with plain numbers and yyyy-mm-dd dates, ready for any spreadsheet. */
    public String csv() {
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < cols.size(); c++) { if (c > 0) sb.append(','); sb.append(csvCell(cols.get(c).title)); }
        sb.append("\r\n");
        for (Row r : rows) {
            for (int c = 0; c < cols.size(); c++) {
                if (c > 0) sb.append(',');
                Object o = r.v[c];
                String s;
                if (o == null) s = "";
                else if (o instanceof Double) {
                    double x = (Double) o;
                    s = cols.get(c).kind == DATE ? day((long) x) : (x == Math.rint(x) ? String.valueOf((long) x) : String.format(Locale.US, "%.1f", x));
                } else s = o.toString();
                sb.append(csvCell(s));
            }
            sb.append("\r\n");
        }
        return sb.toString();
    }
}
