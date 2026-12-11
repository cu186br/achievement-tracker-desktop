package app.achievementtracker.core;

import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Moves things between the app and your Google Sheet (the Achievement Tracker sheet).
 * Pull: statuses, games the sheet knows that the app does not (for example Family Sharing games), the RETRO tab, the buy list.
 * Push: the statuses you chose in the app, and buy-list games the sheet does not have yet.
 * Achievement counts for games the app checks itself are never overwritten.
 */
public final class SheetSync {
    private static final List<String> NAME = Arrays.asList("game list", "game", "name", "title", "game name");
    private static final List<String> STATUS = Arrays.asList("backlog status", "play status", "backlog");
    private static final String BUY = "games to buy", BUY_ID = "buy appid";
    private static final Set<String> VALID = new HashSet<>(Arrays.asList("BACKLOG", "ACTIVE", "IDLE", "COMPLETED"));

    private final SheetBackend sheets;
    private final Store store;
    private final String steamTab, retroTab;
    private final int idleDays;

    public SheetSync(SheetBackend sheets, Store store, String steamTab, String retroTab, int idleDays) {
        this.sheets = sheets;
        this.store = store;
        this.steamTab = steamTab == null ? "" : steamTab.trim();
        this.retroTab = retroTab == null ? "" : retroTab.trim();
        this.idleDays = idleDays;
    }

    public static final class Result {
        public int statuses, gamesAdded, gamesFilled, retroAdded, buyAdded;
        public final List<String> notes = new ArrayList<>();
        public String summary(String verb) {
            StringBuilder sb = new StringBuilder(verb).append(": ");
            sb.append(statuses).append(" statuses, ").append(gamesAdded).append(" new games, ").append(gamesFilled).append(" games filled in, ")
              .append(retroAdded).append(" retro games, ").append(buyAdded).append(" buy-list games.");
            for (String n : notes) sb.append(' ').append(n);
            return sb.toString();
        }
    }

    // ---- reading a tab --------------------------------------------------------------------------

    /** A tab's header row and its game rows. */
    static final class Table {
        final List<String> headers = new ArrayList<>();
        final List<List<Object>> rows = new ArrayList<>();      // game rows only
        final List<Integer> rowNo = new ArrayList<>();          // their 1-based row numbers on the sheet
        final List<List<Object>> grid;
        int nameIdx = -1;

        Table(List<List<Object>> grid) {
            this.grid = grid;
            if (grid.isEmpty()) return;
            for (Object h : grid.get(0)) headers.add(String.valueOf(h).trim().toLowerCase(Locale.ROOT));
            for (int i = 0; i < headers.size(); i++) if (NAME.contains(headers.get(i))) { nameIdx = i; break; }
            if (nameIdx < 0) return;
            for (int r = 1; r < grid.size(); r++) {
                String n = str(grid.get(r), nameIdx);
                if (n.isEmpty()) continue;
                if (n.matches("(?i)^(totals?|overall|summary)$")) break;
                rows.add(grid.get(r));
                rowNo.add(r + 1);
            }
        }

        int col(String... names) {
            for (String n : names) { int i = headers.indexOf(n); if (i >= 0) return i; }
            return -1;
        }

        int statusCol() {
            for (String n : STATUS) { int i = headers.indexOf(n); if (i >= 0) return i; }
            return -1;
        }
    }

    static String str(List<Object> row, int i) {
        if (i < 0 || i >= row.size() || row.get(i) == null) return "";
        Object o = row.get(i);
        if (o instanceof Double && (Double) o == Math.rint((Double) o)) return String.valueOf(((Double) o).longValue());
        return o.toString().trim();
    }

    static double num(List<Object> row, int i) {
        if (i < 0 || i >= row.size() || !(row.get(i) instanceof Number)) return Double.NaN;
        return ((Number) row.get(i)).doubleValue();
    }

    static String norm(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""); }

    static String normStatus(String s) {
        String u = s.trim().toUpperCase(Locale.ROOT);
        if (u.equals("PLAYED")) u = "ACTIVE";
        return VALID.contains(u) ? u : "";
    }

    private List<SheetsClient.Tab> tabs() throws ApiException { return sheets.tabs(); }

    private static SheetsClient.Tab find(List<SheetsClient.Tab> tabs, String name) {
        for (SheetsClient.Tab t : tabs) if (t.title.equalsIgnoreCase(name)) return t;
        return null;
    }

    // ---- pull -----------------------------------------------------------------------------------

    public Result pull() throws ApiException {
        Result res = new Result();
        List<SheetsClient.Tab> tabs = tabs();
        if (find(tabs, steamTab) == null) throw new GoogleException("There is no tab called \"" + steamTab + "\" in the sheet. Tabs found: " + names(tabs) + ".", 0);
        Table t = new Table(sheets.read(find(tabs, steamTab).title));
        if (t.nameIdx < 0) throw new GoogleException("The \"" + steamTab + "\" tab has no GAME LIST column in row 1.", 0);
        pullSteam(t, res);
        pullBuy(t, res);
        if (!retroTab.isEmpty()) {
            SheetsClient.Tab rt = find(tabs, retroTab);
            if (rt == null) res.notes.add("(No \"" + retroTab + "\" tab, so Retro was skipped.)");
            else pullRetro(new Table(sheets.read(rt.title)), res);
        }
        return res;
    }

    private static String names(List<SheetsClient.Tab> tabs) {
        StringBuilder sb = new StringBuilder();
        for (SheetsClient.Tab t : tabs) { if (sb.length() > 0) sb.append(", "); sb.append(t.title); }
        return sb.toString();
    }

    /** Copies hours, collected and total achievements and last-played from the sheet rows into the matching Steam games (by id, then by name). */
    private void pullSteam(Table t, Result res) {
        int ci = t.col("appid"), hi = t.col("hours played"), ui = t.col("collected achies"), ti = t.col("total achies"), li = t.col("last played"), si = t.statusCol();
        Map<Integer, Game> byId = new HashMap<>();
        Map<String, Game> byName = new HashMap<>();
        for (Game g : store.games()) { byId.put(g.appid, g); byName.put(norm(g.name), g); }
        long now = System.currentTimeMillis() / 1000;
        for (List<Object> row : t.rows) {
            String name = str(row, t.nameIdx);
            double idNum = num(row, ci);
            int appid = Double.isNaN(idNum) ? 0 : (int) idNum;
            Game g = appid > 0 ? byId.get(appid) : null;
            if (g == null) g = byName.get(norm(name));
            boolean added = false;
            if (g == null) {
                if (appid <= 0) continue;                       // without an app id the game cannot be kept
                g = new Game(appid);
                g.name = name;
                added = true;
            }
            boolean fill = added || g.checkedAt == 0;           // numbers from the sheet only where the app has none of its own
            if (fill) {
                double u = num(row, ui), tot = num(row, ti), h = num(row, hi), lp = num(row, li);
                if (!Double.isNaN(tot) && tot > 0) { g.total = (int) tot; g.collected = Double.isNaN(u) ? 0 : (int) u; g.noStats = false; }
                if (!Double.isNaN(h)) g.hours = h;
                if (!Double.isNaN(lp) && lp > 0) g.lastPlayed = Math.round((lp - 25569) * 86400);
                if (added) res.gamesAdded++; else res.gamesFilled++;
            }
            String st = si >= 0 ? normStatus(str(row, si)) : "";
            if (!st.isEmpty()) {
                String mine = g.status;
                g.status = "";
                String auto = g.effectiveStatus(now, idleDays);          // what the app would say by itself
                g.status = mine;
                String want = st.equals(auto) ? "" : st;                 // only a status that differs from automatic is kept as yours
                if (!want.equals(g.status)) { g.status = want; res.statuses++; }
            }
            store.saveGame(g);
            byId.put(g.appid, g);
            byName.put(norm(g.name), g);
        }
    }

    /** Adds the games from the sheet's GAMES TO BUY column that are not in the buy list yet. */
    private void pullBuy(Table t, Result res) {
        int bi = t.headers.indexOf(BUY), ii = t.headers.indexOf(BUY_ID);
        if (bi < 0) { res.notes.add("(The sheet has no GAMES TO BUY column, so the buy list was skipped.)"); return; }
        Set<String> haveNames = new HashSet<>();
        Set<Integer> haveIds = new HashSet<>();
        int top = 0;
        for (BuyItem b : store.buy()) { haveNames.add(norm(b.name)); haveIds.add(b.appid); top = Math.max(top, b.priority); }
        for (int r = 1; r < t.grid.size(); r++) {
            List<Object> row = t.grid.get(r);
            String name = str(row, bi);
            if (name.isEmpty() || haveNames.contains(norm(name))) continue;
            double idNum = num(row, ii);
            int id = Double.isNaN(idNum) || idNum <= 0 ? BuyItem.manualId(name) : (int) idNum;
            if (haveIds.contains(id)) continue;
            store.saveBuy(new BuyItem(id, name, ++top));
            haveNames.add(norm(name));
            haveIds.add(id);
            res.buyAdded++;
        }
    }

    /** RETRO rows: the GAME ID is used first; a row without one is matched to a game the app already has by its name. */
    private void pullRetro(Table t, Result res) {
        int gi = t.col("game id"), ci = t.col("console"), ui = t.col("collected achies"), hi = t.col("collected hc achies", "hardcore achies"), ti = t.col("total achies");
        Map<String, RetroGame> byName = new HashMap<>();
        for (RetroGame g : store.retroGames()) byName.put(norm(g.title), g);
        int unmatched = 0;
        for (List<Object> row : t.rows) {
            double idNum = num(row, gi);
            RetroGame g;
            boolean added = false;
            if (!Double.isNaN(idNum) && idNum > 0) {
                int id = (int) idNum;
                g = store.retroGame(id);
                added = g == null;
                if (added) { g = new RetroGame(id); g.title = str(row, t.nameIdx); g.console = str(row, ci); }
            } else {
                g = byName.get(norm(str(row, t.nameIdx)));
                if (g == null) { unmatched++; continue; }
            }
            if (added || g.checkedAt == 0) {
                double u = num(row, ui), h = num(row, hi), tot = num(row, ti);
                if (!Double.isNaN(tot) && tot > 0) g.total = (int) tot;
                if (!Double.isNaN(u)) g.collected = (int) u;
                if (!Double.isNaN(h)) g.hardcore = (int) h;
                if (g.title.isEmpty()) g.title = str(row, t.nameIdx);
                store.saveRetro(g);
                if (added) res.retroAdded++;
            }
        }
        if (unmatched > 0) res.notes.add("(" + unmatched + " retro rows have no GAME ID and no game with that name in the app, so they were skipped. Add their GAME ID in the sheet, or import them from your Want to Play list.)");
    }

    // ---- push -----------------------------------------------------------------------------------

    /** Writes the program's numbers into the sheet; throws when the tab or its GAME LIST column is missing. */
    public Result push() throws ApiException {
        Result res = new Result();
        List<SheetsClient.Tab> tabs = tabs();
        SheetsClient.Tab tab = find(tabs, steamTab);
        if (tab == null) throw new GoogleException("There is no tab called \"" + steamTab + "\" in the sheet. Tabs found: " + names(tabs) + ".", 0);
        Table t = new Table(sheets.read(tab.title));
        if (t.nameIdx < 0) throw new GoogleException("The \"" + steamTab + "\" tab has no GAME LIST column in row 1.", 0);
        List<SheetsClient.Write> writes = new ArrayList<>();

        // statuses you set in the app
        int si = t.statusCol(), ai = t.col("appid");
        if (si < 0) res.notes.add("(The sheet has no BACKLOG STATUS column, so statuses were skipped.)");
        else {
            Map<Integer, Game> byId = new HashMap<>();
            Map<String, Game> byName = new HashMap<>();
            for (Game g : store.games()) if (!g.status.isEmpty()) { byId.put(g.appid, g); byName.put(norm(g.name), g); }
            for (int k = 0; k < t.rows.size(); k++) {
                List<Object> row = t.rows.get(k);
                double idNum = num(row, ai);
                Game g = Double.isNaN(idNum) ? null : byId.get((int) idNum);
                if (g == null) g = byName.get(norm(str(row, t.nameIdx)));
                if (g == null || g.status.equals(normStatus(str(row, si)))) continue;
                writes.add(cell(tab.title, si, t.rowNo.get(k), g.status));
                res.statuses++;
            }
        }

        // buy-list games the sheet does not have
        int bi = t.headers.indexOf(BUY), ii = t.headers.indexOf(BUY_ID);
        if (bi < 0) res.notes.add("(The sheet has no GAMES TO BUY column, so the buy list was skipped.)");
        else {
            Set<String> onSheet = new HashSet<>();
            int lastFilled = 1;
            for (int r = 1; r < t.grid.size(); r++) {
                String n = str(t.grid.get(r), bi);
                if (!n.isEmpty()) { onSheet.add(norm(n)); lastFilled = r + 1; }
            }
            List<BuyItem> add = new ArrayList<>();
            for (BuyItem b : store.buy()) if (!onSheet.contains(norm(b.name))) add.add(b);
            if (!add.isEmpty()) {
                int first = lastFilled + 1, last = lastFilled + add.size();
                if (last > tab.rows) sheets.addRows(tab, last - tab.rows);
                List<List<Object>> names = new ArrayList<>(), ids = new ArrayList<>();
                for (BuyItem b : add) {
                    List<Object> n = new ArrayList<>(); n.add(b.name); names.add(n);
                    List<Object> i = new ArrayList<>(); i.add(b.appid > 0 ? (Object) Long.valueOf(b.appid) : ""); ids.add(i);
                }
                String col = SheetsClient.colLetters(bi);
                writes.add(new SheetsClient.Write(tab.title, col + first + ":" + col + last, names));
                if (ii >= 0) { String ic = SheetsClient.colLetters(ii); writes.add(new SheetsClient.Write(tab.title, ic + first + ":" + ic + last, ids)); }
                res.buyAdded = add.size();
            }
        }
        sheets.write(writes);
        return res;
    }

    private static SheetsClient.Write cell(String tab, int colIdx, int rowNo, String value) {
        List<List<Object>> v = new ArrayList<>();
        List<Object> r = new ArrayList<>();
        r.add(value);
        v.add(r);
        return new SheetsClient.Write(tab, SheetsClient.colLetters(colIdx) + rowNo, v);
    }
}
