package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The sheet's own Apps Script web app, called with a secret code. No Google Cloud project needed.
 * The script answers JSON: {"ok":true,...} or {"ok":false,"error":"..."}.
 */
public final class ScriptClient implements SheetBackend {
    private final Http http;
    private final String url, code;

    public ScriptClient(Http http, String url, String code) {
        this.http = http;
        this.url = url == null ? "" : url.trim();
        this.code = code == null ? "" : code.trim();
    }

    /** Sends one action to the Apps Script web app as JSON and returns its answer; turns sign-in and server errors into readable messages. */
    private Map<String, Object> call(String action, Map<String, Object> extra) throws ApiException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("action", action);
        if (extra != null) body.putAll(extra);
        Http.Response r;
        try { r = http.send("POST", url, null, "text/plain;charset=utf-8", Json.write(body)); }
        catch (IOException e) { throw new GoogleException("Could not reach your sheet's script (" + action + "): " + e.getMessage(), 0); }
        if (r.code == 429) throw new GoogleException("Google says too many requests. Try again in a minute.", 429);
        Object o = null;
        try { o = Json.parse(r.body); } catch (IllegalArgumentException e) { /* not JSON */ }
        if (o == null || !(o instanceof Map)) {
            if (r.code == 401 || r.code == 403 || r.body.toLowerCase(java.util.Locale.ROOT).contains("sign in")) throw new GoogleException("The script link asked for a Google sign-in. Deploy it with \"Who has access: Anyone\" (a separate deployment from your private mobile page).", r.code);
            throw new GoogleException("The link did not answer like the tracker script (code " + r.code + "). Check you copied the whole link ending in /exec.", r.code);
        }
        Map<String, Object> m = Json.map(o);
        if (!Json.bool(m.get("ok"), false)) throw new GoogleException(Json.str(m.get("error"), "The script refused the request."), r.code);
        return m;
    }

    @Override public List<SheetsClient.Tab> tabs() throws ApiException {
        List<SheetsClient.Tab> out = new ArrayList<>();
        for (Object x : Json.list(call("tabs", null).get("tabs"))) {
            SheetsClient.Tab t = new SheetsClient.Tab();
            t.title = Json.str(Json.map(x).get("title"), "");
            t.sheetId = (int) Json.lng(Json.map(x).get("sheetId"), 0);
            t.rows = (int) Json.lng(Json.map(x).get("rows"), 0);
            out.add(t);
        }
        return out;
    }

    @Override public List<List<Object>> read(String tab) throws ApiException {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("tab", tab);
        List<List<Object>> out = new ArrayList<>();
        for (Object row : Json.list(call("read", e).get("values"))) out.add(Json.list(row));
        return out;
    }

    @Override public void write(List<SheetsClient.Write> writes) throws ApiException {
        if (writes.isEmpty()) return;
        List<Object> list = new ArrayList<>();
        for (SheetsClient.Write w : writes) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("tab", w.tab);
            d.put("a1", w.a1);
            d.put("values", w.values);
            list.add(d);
        }
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("writes", list);
        call("write", e);
    }

    /** The BACKLOG STATUS colours set in the sheet, by status word (BACKLOG, ACTIVE, IDLE, COMPLETED) as #rrggbb. */
    public Map<String, String> statusColours() throws ApiException {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : Json.map(call("statusColours", null).get("colours")).entrySet()) {
            String v = Json.str(e.getValue(), "");
            if (ThemeMath.isHex(v)) out.put(e.getKey().toUpperCase(java.util.Locale.ROOT), v.toLowerCase(java.util.Locale.ROOT));
        }
        return out;
    }

    @Override public void addRows(SheetsClient.Tab tab, int count) throws ApiException {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("tab", tab.title);
        e.put("count", count);
        call("addRows", e);
    }
}
