package app.achievementtracker.core;

import java.security.MessageDigest;
import java.util.Map;

/** Reads the update feed (latest.json) and compares version numbers. */
public final class AppUpdate {
    private AppUpdate() { }

    public static final class Info {
        public final String version, jar, sha256, notes;
        public Info(String version, String jar, String sha256, String notes) { this.version = version; this.jar = jar; this.sha256 = sha256; this.notes = notes; }
    }

    /** {"version":"1.1.0","jar":"https://.../achievement-tracker.jar","sha256":"...","notes":"..."}; null when it is not usable. */
    public static Info parse(String json) {
        Map<String, Object> m;
        try { m = Json.map(Json.parse(json)); } catch (RuntimeException e) { return null; }
        String v = Json.str(m.get("version"), "").trim(), jar = Json.str(m.get("jar"), "").trim();
        if (v.isEmpty() || !jar.startsWith("https://")) return null;
        return new Info(v, jar, Json.str(m.get("sha256"), "").trim().toLowerCase(java.util.Locale.ROOT), Json.str(m.get("notes"), "").trim());
    }

    /** True when latest is a higher version than current (numbers split on dots; a leading v is ignored). */
    public static boolean newer(String latest, String current) {
        int[] a = nums(latest), b = nums(current);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int[] nums(String v) {
        String[] p = v.trim().replaceFirst("^[vV]", "").split("[.]");
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            String d = p[i].replaceAll("[^0-9].*$", "");
            try { out[i] = d.isEmpty() ? 0 : Integer.parseInt(d); } catch (NumberFormatException e) { out[i] = 0; }
        }
        return out;
    }

    /**
     * The changelog entries for every version after current up to latest, newest first, each as "Version X" followed by its bullet lines.
     * Reads headings like "## 1.2.0" or "### 1.57.9" and takes the lines under each.
     */
    public static java.util.List<String> missed(String changelog, String current, String latest) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (changelog == null) return out;
        java.util.regex.Pattern head = java.util.regex.Pattern.compile("^#{2,3}\\s+[vV]?(\\d+(?:\\.\\d+)+)\\s*$");
        String ver = null;
        StringBuilder body = new StringBuilder();
        java.util.List<String[]> found = new java.util.ArrayList<>();
        for (String line : changelog.split("\\r?\\n")) {
            java.util.regex.Matcher m = head.matcher(line);
            if (m.matches()) {
                if (ver != null) found.add(new String[]{ver, body.toString().trim()});
                ver = m.group(1);
                body.setLength(0);
            } else if (line.startsWith("#")) {
                if (ver != null) found.add(new String[]{ver, body.toString().trim()});
                ver = null;
                body.setLength(0);
            } else if (ver != null) body.append(line.replace("**", "")).append('\n');
        }
        if (ver != null) found.add(new String[]{ver, body.toString().trim()});
        for (String[] f : found)
            if (newer(f[0], current) && !newer(f[0], latest)) out.add("Version " + f[0] + (f[1].isEmpty() ? "" : "\n" + f[1]));
        java.util.Collections.reverse(out);      // the file runs oldest to newest
        return out;
    }

    public static String sha256(byte[] data) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
