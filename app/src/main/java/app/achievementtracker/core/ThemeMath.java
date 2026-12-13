package app.achievementtracker.core;

/** The web page's theme maths, so the app's colours come out the same. Colours are 0xRRGGBB ints. */
public final class ThemeMath {
    private ThemeMath() { }

    public static final class Theme {
        public String name;
        public int bg, card, line, text, muted, track, chip, errbg, errline;
        public boolean light;
    }

    /** Theme keys in the order the Options screen shows them. */
    public static final String[] KEYS = {"dark", "black", "light", "midnight", "forest", "mocha", "paper", "custom", "auto"};

    public static final String[][] ACCENTS = {{"Teal", "#4cc9b0"}, {"Blue", "#7aa2ff"}, {"Amber", "#f2b84b"}, {"Purple", "#c792ea"}, {"Pink", "#ff7a90"}, {"Green", "#7bd88f"},
            {"Sky", "#4fc3f7"}, {"Indigo", "#8c8cff"}, {"Lavender", "#b9a7ff"}, {"Rose", "#f78fb3"}, {"Red", "#ff6b6b"}, {"Coral", "#ff8a65"},
            {"Orange", "#ff9e64"}, {"Gold", "#ffd166"}, {"Lime", "#c3e88d"}, {"Mint", "#5eead4"}};

    public static final String DEF_ACCENT = "#4cc9b0";
    public static final String[] DEF_CUSTOM = {"#1b1530", "#261e42", "#efeaff"};      // bg, card, text

    public static boolean isHex(String h) { return h != null && h.matches("#[0-9a-fA-F]{6}"); }

    public static int parse(String h) { return Integer.parseInt(h.substring(1), 16); }

    public static String label(String key) {
        if (key.equals("auto")) return "Match system";
        if (key.equals("custom")) return "Custom";
        return key.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + key.substring(1);
    }

    private static double chan(int c, int shift) {
        double v = ((c >> shift) & 255) / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    public static double lum(int c) { return 0.2126 * chan(c, 16) + 0.7152 * chan(c, 8) + 0.0722 * chan(c, 0); }

    public static double ratio(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    public static int mix(int a, int b, double t) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= ((int) Math.round(x + (y - x) * t) & 255) << shift;
        }
        return out;
    }

    /** Moves a colour toward black (light page) or white (dark page) until it reads clearly against the page. */
    public static int readable(int c, int bg, double want) {
        int to = lum(bg) > 0.5 ? 0x000000 : 0xFFFFFF;
        for (int i = 0; i < 20 && ratio(c, bg) < want; i++) c = mix(c, to, 0.08);
        return c;
    }

    private static double worst(int c, int bg, int card) { return Math.min(ratio(c, bg), ratio(c, card)); }

    public static Theme make(String name, int bg, int card, int text) {
        int tx = readable(readable(text, bg, 7), card, 7);
        boolean light = lum(bg) > 0.5;
        if (worst(tx, bg, card) < 4.5) tx = worst(0x000000, bg, card) >= worst(0xFFFFFF, bg, card) ? 0x000000 : 0xFFFFFF;
        Theme t = new Theme();
        t.name = name; t.bg = bg; t.card = card; t.text = tx; t.light = light;
        t.line = mix(bg, tx, 0.16);
        t.muted = readable(mix(tx, bg, 0.35), card, 4.5);
        t.track = mix(bg, tx, 0.2);
        t.chip = mix(bg, tx, 0.32);
        t.errbg = light ? 0xffebe9 : 0x3a1d1d;
        t.errline = light ? 0xff8182 : 0x7a3030;
        return t;
    }

    private static Theme fixed(String name, int bg, int card, int line, int text, int muted, int track, int chip, boolean light) {
        Theme t = new Theme();
        t.name = name; t.bg = bg; t.card = card; t.line = line; t.text = text; t.muted = muted; t.track = track; t.chip = chip; t.light = light;
        t.errbg = light ? 0xffebe9 : 0x3a1d1d;
        t.errline = light ? 0xff8182 : 0x7a3030;
        return t;
    }

    /** The theme for a key. "auto" follows the system (systemIsDark); "custom" uses the three custom colours. */
    public static Theme theme(String key, String[] custom, boolean systemIsDark) {
        if (key.equals("auto")) key = systemIsDark ? "dark" : "light";
        switch (key) {
            case "black": return fixed("Black", 0x000000, 0x0d1014, 0x1f262e, 0xe6edf3, 0x9aa7b4, 0x242d37, 0x33404f, false);
            case "light": return fixed("Light", 0xf6f8fa, 0xffffff, 0xd8dee4, 0x1f2328, 0x57606a, 0xd8dee4, 0xa9b4bf, true);
            case "midnight": return make("Midnight", 0x0b1026, 0x141b3a, 0xdfe6ff);
            case "forest": return make("Forest", 0x0e1a14, 0x16261d, 0xe3f1e8);
            case "mocha": return make("Mocha", 0x1c1512, 0x2a201b, 0xf1e6dc);
            case "paper": return make("Paper", 0xf4ecd8, 0xfbf6e8, 0x2b2417);
            case "custom": {
                String[] c = cleanCustom(custom);
                return make("Custom", parse(c[0]), parse(c[1]), parse(c[2]));
            }
            default: return fixed("Dark", 0x0f1419, 0x18202a, 0x243040, 0xe6edf3, 0x9aa7b4, 0x2a3644, 0x33404f, false);
        }
    }

    public static String[] cleanCustom(String[] c) {
        String[] out = new String[3];
        for (int i = 0; i < 3; i++) out[i] = c != null && c.length > i && isHex(c[i]) ? c[i].toLowerCase(java.util.Locale.ROOT) : DEF_CUSTOM[i];
        return out;
    }

    /** The accent, nudged until it reads against the page, as the web page does. */
    public static int accent(String hex, Theme t) {
        return readable(parse(isHex(hex) ? hex.toLowerCase(java.util.Locale.ROOT) : DEF_ACCENT), t.bg, 4.5);
    }

    /** Dark or white text for use on top of the accent. */
    public static int onAccent(int acc) { return ratio(0x0b1117, acc) >= ratio(0xFFFFFF, acc) ? 0x0b1117 : 0xFFFFFF; }
}
