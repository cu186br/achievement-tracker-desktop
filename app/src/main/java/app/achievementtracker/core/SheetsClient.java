package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The Google Sheets API (version 4), as the service account. */
public final class SheetsClient implements SheetBackend {
    private static final String API = "https://sheets.googleapis.com/v4/spreadsheets/";
    private final Http http;
    private final GoogleAuth auth;
    private final String id;

    public SheetsClient(Http http, GoogleAuth auth, String spreadsheetIdOrUrl) {
        this.http = http;
        this.auth = auth;
        this.id = idFrom(spreadsheetIdOrUrl);
    }

    /** The spreadsheet id from a full sheet link, or the text itself if it already is an id. */
    public static String idFrom(String s) {
        if (s == null) return "";
        s = s.trim();
        int i = s.indexOf("/d/");
        if (i >= 0) {
            int start = i + 3, end = start;
            while (end < s.length() && (Character.isLetterOrDigit(s.charAt(end)) || s.charAt(end) == '-' || s.charAt(end) == '_')) end++;
            return s.substring(start, end);
        }
        return s;
    }

    public String id() { return id; }

    public static final class Tab {
        public String title = "";
        public int sheetId;
        public int rows;
    }

    private static String quote(String tab) { return "'" + tab.replace("'", "''") + "'"; }

    private static String pathEnc(String s) { return SteamClient.enc(s).replace("+", "%20"); }

    /** Sends one request to the Google Sheets API with the sign-in token and returns the parsed answer; what names the step for error messages. */
    private Object call(String method, String url, String body, String what) throws ApiException {
        Map<String, String> h = new HashMap<>();
        h.put("Authorization", "Bearer " + auth.token());
        Http.Response r;
        try { r = http.send(method, url, h, body == null ? null : "application/json", body); }
        catch (IOException e) { throw new GoogleException("Could not reach Google Sheets (" + what + "): " + e.getMessage(), 0); }
        Object o = null;
        try { o = Json.parse(r.body); } catch (IllegalArgumentException e) { /* not JSON */ }
        if (r.code == 429) throw new GoogleException("Google Sheets says too many requests. Try again in a minute.", 429);
        if (r.code >= 400) {
            String msg = Json.str(Json.path(o, "error", "message"), "");
            if (r.code == 403 && msg.toLowerCase(java.util.Locale.ROOT).contains("has not been used")) throw new GoogleException("The Google Sheets API is switched off for your Google Cloud project. Open the project, search for Google Sheets API and click Enable.", r.code);
            if (r.code == 403) throw new GoogleException("The service account cannot open this sheet. Share the sheet with " + auth.account().email + " as Editor.", r.code);
            if (r.code == 404) throw new GoogleException("Google could not find that spreadsheet. Check the link, and that it is shared with " + auth.account().email + ".", r.code);
            if (r.code == 400 && msg.toLowerCase(java.util.Locale.ROOT).contains("range")) throw new GoogleException("That tab name was not found in the sheet (" + what + "). Check the spelling.", r.code);
            throw new GoogleException("Google Sheets error (" + what + ", code " + r.code + ")" + (msg.isEmpty() ? "" : ": " + msg), r.code);
        }
        if (o == null) throw new GoogleException("Google Sheets sent something unreadable (" + what + ").", r.code);
        return o;
    }

    @Override public List<Tab> tabs() throws ApiException {
        Object o = call("GET", API + pathEnc(id) + "?fields=" + SteamClient.enc("sheets.properties(sheetId,title,gridProperties.rowCount)"), null, "the sheet");
        List<Tab> out = new ArrayList<>();
        for (Object x : Json.list(Json.map(o).get("sheets"))) {
            Object p = Json.map(x).get("properties");
            Tab t = new Tab();
            t.title = Json.str(Json.path(p, "title"), "");
            t.sheetId = (int) Json.lng(Json.path(p, "sheetId"), 0);
            t.rows = (int) Json.lng(Json.path(p, "gridProperties", "rowCount"), 0);
            out.add(t);
        }
        return out;
    }

    /** Everything on a tab as rows of values (numbers stay numbers, dates come as serial numbers). Rows may be shorter than the header. */
    @Override public List<List<Object>> read(String tab) throws ApiException {
        Object o = call("GET", API + pathEnc(id) + "/values/" + pathEnc(quote(tab)) + "?valueRenderOption=UNFORMATTED_VALUE&dateTimeRenderOption=SERIAL_NUMBER&majorDimension=ROWS", null, "tab " + tab);
        List<List<Object>> out = new ArrayList<>();
        for (Object row : Json.list(Json.map(o).get("values"))) out.add(Json.list(row));
        return out;
    }

    /** One group of cells to write: a range like 'TAB'!H5 and the values going into it, row by row. */
    public static final class Write {
        public final String range, tab, a1;
        public final List<List<Object>> values;
        public Write(String tab, String a1, List<List<Object>> values) { this.tab = tab; this.a1 = a1; this.range = quote(tab) + "!" + a1; this.values = values; }
    }

    @Override public void write(List<Write> writes) throws ApiException {
        if (writes.isEmpty()) return;
        List<Object> data = new ArrayList<>();
        for (Write w : writes) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("range", w.range);
            d.put("values", w.values);
            data.add(d);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("valueInputOption", "RAW");
        body.put("data", data);
        call("POST", API + pathEnc(id) + "/values:batchUpdate", Json.write(body), "writing");
    }

    /** Adds empty rows at the bottom of a tab so a longer list fits. */
    @Override public void addRows(Tab tab, int count) throws ApiException {
        Map<String, Object> dim = new LinkedHashMap<>();
        dim.put("sheetId", tab.sheetId);
        dim.put("dimension", "ROWS");
        dim.put("length", count);
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("appendDimension", dim);
        List<Object> reqs = new ArrayList<>();
        reqs.add(req);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requests", reqs);
        call("POST", API + pathEnc(id) + ":batchUpdate", Json.write(body), "adding rows");
    }

    public static String colLetters(int zeroBased) {
        StringBuilder sb = new StringBuilder();
        int n = zeroBased + 1;
        while (n > 0) { int r = (n - 1) % 26; sb.insert(0, (char) ('A' + r)); n = (n - 1) / 26; }
        return sb.toString();
    }
}
