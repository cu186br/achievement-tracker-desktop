package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

/** Colours, fonts and the small custom-drawn parts (cards, buttons, bars, badges) that give the program its look. */
final class Look {
    private Look() { }

    static int bg, side, card, text, muted, line, acc, onAcc, chip, track;
    /** Text colour on a plain button (-1: the normal text colour). */
    static int onChip = -1;
    /** Colours of a chosen row in lists, drop-downs and menus. */
    static int selBg, selFg;
    private static Boolean fadeOk, shapeOk;

    /**
     * Whether a whole window may be faded (setOpacity). On a virtual machine or a desktop without a compositor (many Linux set-ups) this
     * makes the window flash on every step, so the fade is skipped there and the window simply closes.
     */
    static boolean windowFade() {
        if (fadeOk == null) {
            boolean linux = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux");
            boolean ok;
            try { ok = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.TRANSLUCENT); } catch (Throwable e) { ok = false; }
            fadeOk = ok && !linux && !"off".equals(System.getProperty("at.fade"));
        }
        return fadeOk;
    }

    /** Whether a window with see-through corners can be drawn without flicker (same reasoning as windowFade). */
    static boolean windowShape() {
        if (shapeOk == null) {
            boolean ok;
            try { ok = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT); } catch (Throwable e) { ok = false; }
            shapeOk = ok && !System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux");
        }
        return shapeOk;
    }

    static int fieldBg() { return skin != null && skin.field != null ? skin.field : card; }
    static int fieldFg() { return skin != null && skin.onField != null ? skin.onField : text; }
    static boolean light;
    static float scale = 1f;
    static String family = "SansSerif";
    /** Accessibility: no tab/page animations, a colour-blind palette ("off", "red-green", "blue-yellow"), a dyslexia-friendly font. */
    static boolean still, dyslexia;
    /** The chosen theme file's look, or null for the built-in one. */
    static Skin skin;
    static boolean motionOn(String key) { return !animOff() && (skin == null || skin.motionOn(key)); }
    /** Applies the theme's text case (and the like) to a label. */
    static String tc(String t) {
        if (skin == null || t == null) return t;
        return "upper".equals(skin.textCase) ? t.toUpperCase(Locale.ROOT) : "lower".equals(skin.textCase) ? t.toLowerCase(Locale.ROOT) : t;
    }
    static String cb = "off";
    /** The font actually used for the dyslexia option, or "" when none is installed. */
    static String dyslexiaFont = "";

    /** True when animations are off, by the setting or the developer switch. */
    /** False when the person turned the theme's own mouse pointers off in Settings. */
    static boolean cursorsOn = true;

    static boolean animOff() { return still || "off".equals(System.getProperty("at.animations")); }

    /** Maps a good/bad/warning colour to one that reads for the chosen kind of colour blindness. */
    static int sem(int rgb) {
        if ("off".equals(cb) && skin != null) {
            int r0 = rgb & 0xffffff;
            boolean g0 = r0 == 0x2e9e5b || r0 == 0x7bd88f || r0 == 0x4cd7a7 || r0 == 0x66cc33 || r0 == 0xa4d007 || r0 == 0x4c6b22;
            boolean b0 = r0 == 0xff5d73 || r0 == 0xff6b6b || r0 == 0xff6633 || r0 == 0xff5a5f;
            boolean w0 = r0 == 0xffd54a || r0 == 0xffcc33;
            if (g0 && skin.good != null) return skin.good;
            if (b0 && skin.bad != null) return skin.bad;
            if (w0 && skin.warn != null) return skin.warn;
            return rgb;
        }
        if ("off".equals(cb)) return rgb;
        int r = rgb & 0xffffff;
        boolean good = r == 0x2e9e5b || r == 0x7bd88f || r == 0x4cd7a7 || r == 0x66cc33 || r == 0xa4d007 || r == 0x4c6b22;
        boolean bad = r == 0xff5d73 || r == 0xff6b6b || r == 0xff6633 || r == 0xff5a5f;
        boolean warn = r == 0xffd54a || r == 0xffcc33;
        if ("red-green".equals(cb)) return good ? (r == 0x2e9e5b || r == 0x4c6b22 ? 0x0072b2 : 0x56b4e9) : bad ? 0xe69f00 : warn ? 0xf0e442 : rgb;
        return good ? (r == 0x2e9e5b || r == 0x4c6b22 ? 0x009e73 : 0x7be0b5) : bad ? 0xd55e00 : warn ? 0xcc79a7 : rgb;      // blue-yellow
    }

    static Color c(int rgb) { return new Color(rgb); }

    static Color c(String hex) { return new Color(ThemeMath.isHex(hex) ? ThemeMath.parse(hex) : 0x4cc9b0); }

    // the level ring and the name and picture on the profile (Settings > Appearance > Profile look)
    static boolean ringOn = true;
    static int ringThick = 9, ringSize = 104, ringStyle = 0, ringFill = -1, ringTrack = -1, nameSize = 30, picSize = 56;

    private static int intPref(Store s, String k, int def, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, Integer.parseInt(s.pref(k, "").trim()))); } catch (NumberFormatException e) { return def; }
    }

    /** A ring colour the theme names: a key (text, accent, muted) or #rrggbb; -1 when it names none. */
    static int ringColour(String v) {
        switch (v) {
            case "text": return text;
            case "accent": return acc;
            case "muted": return muted;
            default: return ThemeMath.isHex(v) ? ThemeMath.parse(v) : -1;
        }
    }

    private static int hexPref(Store s, String k) { String v = s.pref(k, ""); return ThemeMath.isHex(v) ? ThemeMath.parse(v) : -1; }

    /**
     * Reads the settings and the theme and works out every colour, size and font the window uses (the Swing defaults are set last).
     * The order matters: the chosen skin overrides the built-in colours, and the font choice depends on the skin.
     */
    static void load(Store store) {
        ringFill = hexPref(store, "ring_fill"); ringTrack = hexPref(store, "ring_track");
        nameSize = intPref(store, "name_size", 30, 16, 56); picSize = intPref(store, "pic_size", 56, 24, 140);
        String[] custom = {store.pref("c_bg", ""), store.pref("c_card", ""), ""};      // the text colour is chosen by the theme itself, so it always reads on the background
        ThemeMath.Theme t = ThemeMath.theme(store.pref("theme", "dark"), custom, true);
        bg = t.bg; card = t.card; text = t.text; muted = t.muted; line = t.line; chip = t.chip; track = t.track; light = t.light;
        side = ThemeMath.mix(t.bg, 0x000000, t.light ? 0.06 : 0.28);
        acc = ThemeMath.accent(store.pref("accent", ThemeMath.DEF_ACCENT), t);
        onAcc = ThemeMath.onAccent(acc);
        skin = Skins.find(store.pref("skin", ""));
        if (skin != null) skin.applyOptions(store);
        // the level ring: what the person chose, else what the theme says, else the built-in look
        Skin rs = skin;
        ringThick = intPref(store, "ring_thick", rs != null && rs.ringThick > 0 ? rs.ringThick : 9, 3, 26);
        ringSize = intPref(store, "ring_size", rs != null && rs.ringSize > 0 ? rs.ringSize : 104, 70, 220);
        ringStyle = store.pref("ring_style", "").isEmpty() ? (rs == null ? 0 : Rings.index(rs.ringStyle)) : intPref(store, "ring_style", 0, 0, Rings.NAMES.length - 1);
        ringOn = !"0".equals(store.pref("ring_on", "1"));
        onChip = -1;
        if (skin != null) {
            Skin k = skin;
            if (k.bg != null) bg = k.bg;
            if (k.card != null) card = k.card;
            if (k.text != null) text = k.text;
            if (k.muted != null) muted = k.muted;
            if (k.line != null) line = k.line;
            if (k.chip != null) chip = k.chip;
            if (k.track != null) track = k.track;
            if (k.bg != null) light = ThemeMath.lum(bg) > 0.5;
            side = k.side != null ? k.side : ThemeMath.mix(bg, 0x000000, light ? 0.06 : 0.28);
            if (k.accent != null && (k.accentLocked || store.pref("accent", "").isEmpty())) acc = k.accent;
            onAcc = k.onAccent != null ? k.onAccent : ThemeMath.onAccent(acc);
            if (k.onChip != null) onChip = k.onChip;
        }
        selBg = skin != null && skin.sel != null ? skin.sel : acc;
        selFg = skin != null && skin.onSel != null ? skin.onSel : onAcc;
        loadFonts(store);
        applyUiDefaults();
    }

    /** Text size and the accessibility options, then the font family: a theme font, else the first nice font installed; the dyslexia-friendly font wins when that option is on. */
    private static void loadFonts(Store store) {
        try { scale = Math.max(0.85f, Math.min(1.6f, Integer.parseInt(store.pref("ui_size", "20")) / 13f)); } catch (NumberFormatException e) { scale = 20 / 13f; }
        family = "SansSerif";
        if (skin != null && !skin.fontFile.isEmpty()) families = null;      // a theme font was just added
        java.util.Set<String> have = fontFamilies();                 // listing every installed font is slow, so it is done once
        if (have.contains("Segoe UI")) family = "Segoe UI";
        else for (String f : new String[]{"Inter", "SF Pro Text", "Helvetica Neue"}) if (have.contains(f)) { family = f; break; }
        still = "1".equals(store.pref("a11y_still", "0"));
        cursorsOn = !"0".equals(store.pref("cursors_on", "1"));
        dyslexia = "1".equals(store.pref("a11y_dys", "0"));
        cb = store.pref("a11y_cb", "off");
        if (!"red-green".equals(cb) && !"blue-yellow".equals(cb)) cb = "off";
        dyslexiaFont = "";
        for (String f : new String[]{"OpenDyslexic", "OpenDyslexic3", "Lexend", "Atkinson Hyperlegible", "Comic Sans MS", "Verdana", "Trebuchet MS", "Tahoma"}) if (have.contains(f)) { dyslexiaFont = f; break; }
        if (skin != null) {
            java.awt.Font own = skin.loadFont();
            if (own != null) family = own.getFamily();
            else for (String f : skin.fonts) if (have.contains(f)) { family = f; break; }
        }
        if (dyslexia && !dyslexiaFont.isEmpty()) family = dyslexiaFont;
    }

    /** Pushes the colours and fonts into the Swing defaults so dialogs, menus, tooltips and text boxes match the theme. */
    private static void applyUiDefaults() {
        FONTS.clear();
        UIManager.put("CheckBox.icon", new CheckIcon());
        UIManager.put("CheckBox.textIconGap", 9);
        UIManager.put("Panel.background", c(bg));
        UIManager.put("OptionPane.background", c(bg));
        UIManager.put("OptionPane.messageForeground", c(text));
        UIManager.put("OptionPane.messageFont", f(13, false));
        UIManager.put("Label.foreground", c(text));
        UIManager.put("ToolTip.background", c(skin != null && skin.tooltip != null ? skin.tooltip : card));
        UIManager.put("ToolTip.foreground", c(skin != null && skin.onTooltip != null ? skin.onTooltip : text));
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(c(ThemeMath.mix(card, text, 0.25))), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        UIManager.put("ToolTip.font", f(12, false));
        UIManager.put("PopupMenu.background", c(card));
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(c(line)));
        UIManager.put("MenuItem.background", c(card));
        UIManager.put("MenuItem.foreground", c(text));
        UIManager.put("MenuItem.selectionBackground", c(selBg));
        UIManager.put("MenuItem.selectionForeground", c(selFg));
        UIManager.put("MenuItem.acceleratorForeground", c(muted));
        UIManager.put("MenuItem.font", f(13, false));
        UIManager.put("ComboBox.buttonDarkShadow", c(line));
        UIManager.put("ComboBox.buttonHighlight", c(chip));
        UIManager.put("ComboBox.buttonShadow", c(chip));
        UIManager.put("ComboBox.disabledBackground", c(card));
        UIManager.put("CheckBoxMenuItem.background", c(card));
        UIManager.put("CheckBoxMenuItem.foreground", c(text));
        UIManager.put("CheckBoxMenuItem.selectionBackground", c(acc));
        UIManager.put("CheckBoxMenuItem.selectionForeground", c(onAcc));
        UIManager.put("ComboBox.background", c(card));
        UIManager.put("ComboBox.foreground", c(text));
        UIManager.put("ComboBox.selectionBackground", c(selBg));
        UIManager.put("ComboBox.selectionForeground", c(selFg));
        UIManager.put("ComboBox.font", f(13, false));
        UIManager.put("ComboBox.buttonBackground", c(chip));
        UIManager.put("TextField.background", c(fieldBg()));
        UIManager.put("TextField.foreground", c(fieldFg()));
        UIManager.put("TextField.caretForeground", c(text));
        UIManager.put("TextField.font", f(13, false));
        UIManager.put("PasswordField.background", c(card));
        UIManager.put("PasswordField.foreground", c(text));
        UIManager.put("PasswordField.caretForeground", c(text));
        UIManager.put("TextArea.background", c(fieldBg()));
        UIManager.put("TextArea.foreground", c(fieldFg()));
        UIManager.put("TextArea.caretForeground", c(text));
        UIManager.put("TextArea.font", f(13, false));
        UIManager.put("CheckBox.background", c(bg));
        UIManager.put("CheckBox.foreground", c(text));
        UIManager.put("CheckBox.font", f(13, false));
        UIManager.put("Spinner.background", c(fieldBg()));
        UIManager.put("Spinner.foreground", c(fieldFg()));
        UIManager.put("List.background", c(card));
        UIManager.put("List.foreground", c(text));
        UIManager.put("List.selectionBackground", c(selBg));
        UIManager.put("List.selectionForeground", c(selFg));
        UIManager.put("ScrollPane.background", c(bg));
        UIManager.put("Button.background", c(chip));
        UIManager.put("Button.foreground", c(text));
        UIManager.put("Slider.background", c(bg));
        UIManager.put("Slider.foreground", c(acc));
        UIManager.put("ColorChooser.background", c(bg));
        UIManager.put("TabbedPane.background", c(bg));
        UIManager.put("TabbedPane.foreground", c(text));
        UIManager.put("TabbedPane.contentAreaColor", c(bg));
        UIManager.put("TabbedPane.selected", c(card));
        UIManager.put("TabbedPane.light", c(bg));
        UIManager.put("TabbedPane.highlight", c(bg));
        UIManager.put("TabbedPane.shadow", c(bg));
        UIManager.put("TabbedPane.darkShadow", c(bg));
        UIManager.put("TabbedPane.focus", c(acc));
        UIManager.put("TabbedPane.font", f(13, false));
    }

    private static java.util.Set<String> families;
    private static final java.util.Map<String, Font> FONTS = new java.util.HashMap<>();

    private static synchronized java.util.Set<String> fontFamilies() {
        if (families == null) families = new java.util.HashSet<>(java.util.Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        return families;
    }
    private static final java.util.Map<String, String> SYMBOL_FONT = new java.util.HashMap<>();

    /**
     * The font, or a font that has every character of the text when the normal one lacks some (checkmarks and stars are missing
     * from Segoe UI and would show as empty boxes).
     */
    static Font safe(Font f, String text) {
        if (text == null || text.isEmpty()) return f;
        boolean plain = true;
        for (int i = 0; i < text.length() && plain; i++) { char ch = text.charAt(i); plain = ch >= 0x20 && ch < 0x7f; }
        return plain ? f : safeSlow(f, text);                     // ordinary text needs no check
    }

    private static synchronized Font safeSlow(Font f, String text) {
        if (f.canDisplayUpTo(text) < 0) return f;
        String key = text.replaceAll("[\\x20-\\x7E]", "");
        String fam = SYMBOL_FONT.get(key);
        if (fam == null) {
            java.util.Set<String> families = fontFamilies();
            fam = Font.DIALOG;
            for (String n : new String[]{"Segoe UI Symbol", "Segoe UI Emoji", "Arial Unicode MS", "Apple Symbols", "DejaVu Sans", "Noto Sans Symbols", "Noto Sans Symbols 2"}) {
                if (families.contains(n) && new Font(n, Font.PLAIN, 12).canDisplayUpTo(text) < 0) { fam = n; break; }
            }
            SYMBOL_FONT.put(key, fam);
        }
        return new Font(fam, f.getStyle(), 1).deriveFont(f.getSize2D());
    }

    static Font f(float size, boolean bold) {
        String k = size + (bold ? "b" : "p");
        synchronized (FONTS) {
            Font ft = FONTS.get(k);
            if (ft == null) {
                boolean b = bold && (skin == null || skin.bold);
                float fs = size * scale * (skin == null ? 1f : skin.fontScale);
                ft = new Font(family, b ? Font.BOLD : Font.PLAIN, 1).deriveFont(fs);
                float track = Math.max(dyslexia ? 0.04f : 0f, skin == null ? 0f : skin.tracking);
                if (track != 0f) { java.util.Map<java.awt.font.TextAttribute, Object> at = new java.util.HashMap<>(); at.put(java.awt.font.TextAttribute.TRACKING, track); ft = ft.deriveFont(at); }
                FONTS.put(k, ft);
            }
            return ft;
        }
    }

    static String num(long v) { return String.format(Locale.US, "%,d", v); }

    static JLabel label(String t, float size, int color, boolean bold) {
        t = tc(t);
        JLabel l = new JLabel(t);
        l.setFont(safe(f(size, bold), t));
        l.setForeground(c(color));
        return l;
    }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, skin != null && skin.crisp ? RenderingHints.VALUE_TEXT_ANTIALIAS_OFF : RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** Light, inner light, inner shadow and outer dark colours of a 3D frame. */
    static int[] bevelCols() {
        if (skin != null && skin.bevel != null) return skin.bevel;
        return new int[]{ThemeMath.mix(card, 0xFFFFFF, 0.8), ThemeMath.mix(card, 0xFFFFFF, 0.4), ThemeMath.mix(card, 0x000000, 0.45), ThemeMath.mix(card, 0x000000, 0.8)};
    }

    /** A two-line 3D frame (the classic raised button or sunken text box). */
    static void bevel(Graphics2D g, int x, int y, int w, int h, boolean raised) {
        int[] c = bevelCols();
        int ohi = raised ? c[0] : c[2], olo = raised ? c[3] : c[0], ihi = raised ? c[1] : c[3], ilo = raised ? c[2] : c[1];
        g.setColor(c(ohi)); g.fillRect(x, y, w - 1, 1); g.fillRect(x, y, 1, h - 1);
        g.setColor(c(olo)); g.fillRect(x, y + h - 1, w, 1); g.fillRect(x + w - 1, y, 1, h);
        g.setColor(c(ihi)); g.fillRect(x + 1, y + 1, w - 3, 1); g.fillRect(x + 1, y + 1, 1, h - 3);
        g.setColor(c(ilo)); g.fillRect(x + 1, y + h - 2, w - 2, 1); g.fillRect(x + w - 2, y + 1, 1, h - 2);
    }

    /** A border that draws the two-line 3D frame. */
    static final class BevelBorder implements javax.swing.border.Border {
        private final boolean raised;
        BevelBorder(boolean raised) { this.raised = raised; }
        @Override public void paintBorder(Component c, Graphics g0, int x, int y, int w, int h) { Graphics2D g = (Graphics2D) g0.create(); bevel(g, x, y, w, h, raised); g.dispose(); }
        @Override public Insets getBorderInsets(Component c) { return new Insets(2, 2, 2, 2); }
        @Override public boolean isBorderOpaque() { return true; }
    }

    /** The outline of text boxes and drop-downs: a thin line, or the sunken 3D frame. */
    static javax.swing.border.Border fieldBorder() {
        return skin != null && "sunken".equals(skin.fields) ? new BevelBorder(false) : BorderFactory.createLineBorder(c(line));
    }

    /** A title bar background: the theme's gradient, with rounded top corners when the theme has rounded corners. */
    static void titleFill(Graphics2D g, int w, int h) {
        Skin k = skin;
        if (k == null || k.titleGradient == null) { g.setColor(c(acc)); g.fillRect(0, 0, w, h); return; }
        int n = k.titleGradient.length;
        float[] fr = new float[n];
        Color[] cs = new Color[n];
        boolean v = "vertical".equals(k.titleDirection);
        for (int i = 0; i < n; i++) { fr[i] = i / (float) (n - 1); cs[i] = c(k.titleGradient[i]); }
        Graphics2D g2 = (Graphics2D) g.create();
        float r = rad(8);
        if (r > 0) g2.clip(new RR(0, 0, w, h + r, 8, 8));
        g2.setPaint(new LinearGradientPaint(0, 0, v ? 0 : w, v ? h : 0, fr, cs));
        g2.fillRect(0, 0, w, h);
        g2.dispose();
    }

    /** A vertical gradient from the colours given (top to bottom). */
    static void vGradient(Graphics2D g, int[] cols, int x, int y, int w, int h) {
        int n = cols.length;
        float[] fr = new float[n];
        Color[] cs = new Color[n];
        for (int i = 0; i < n; i++) { fr[i] = i / (float) Math.max(1, n - 1); cs[i] = c(cols[i]); }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setPaint(new LinearGradientPaint(0, y, 0, y + h, fr, cs));
        g2.fillRect(x, y, w, h);
        g2.dispose();
    }

    /** A rounded rectangle whose corners follow the theme (square when the theme says so). */
    static final class RR extends RoundRectangle2D.Float {
        RR(float x, float y, float w, float h, float aw, float ah) { super(x, y, w, h, rad(aw), rad(ah)); }
    }
    static float rad(float r) { return skin == null ? r : r * skin.radius; }

    /** Extra room inside a panel for the theme's shadow and double frame. */
    static int framePad() { return skin == null ? 0 : "double".equals(skin.frame) ? 4 : 0; }
    static int shadowX() { return skin == null ? 0 : skin.shadowDx; }
    static int shadowY() { return skin == null ? 0 : skin.shadowDy; }

    /** Draws the outline of a shape in the theme's frame style (line, double, bevel, Windows 95 or sunken) with the given colour and width. */
    private static void edge(Graphics2D g, float x, float y, float w, float h, float r, int colour, float bw, String frame) {
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(bw));
        if ("win95".equals(frame) || "sunken".equals(frame)) {
            bevel(g, Math.round(x), Math.round(y), Math.round(w), Math.round(h), "win95".equals(frame));
        } else if ("bevel".equals(frame)) {
            int hi = ThemeMath.mix(colour, 0xFFFFFF, 0.55), lo = ThemeMath.mix(colour, 0x000000, 0.55);
            g.setColor(c(hi));
            g.fill(new java.awt.geom.Rectangle2D.Float(x, y, w, bw));
            g.fill(new java.awt.geom.Rectangle2D.Float(x, y, bw, h));
            g.setColor(c(lo));
            g.fill(new java.awt.geom.Rectangle2D.Float(x, y + h - bw, w, bw));
            g.fill(new java.awt.geom.Rectangle2D.Float(x + w - bw, y, bw, h));
        } else if ("double".equals(frame)) {
            g.setColor(c(colour));
            g.draw(new RR(x + bw / 2, y + bw / 2, w - bw, h - bw, r, r));
            float in = bw * 2 + 1;
            g.draw(new RR(x + in + bw / 2, y + in + bw / 2, w - 2 * in - bw, h - 2 * in - bw, r / 2, r / 2));
        } else if (!"none".equals(frame)) {
            g.setColor(c(colour));
            g.draw(new RR(x + bw / 2, y + bw / 2, w - bw, h - bw, r, r));
        }
        g.setStroke(old);
    }

    // Scaling a big theme picture and clipping it to a rounded panel is the slowest thing a frame does, and it gives the same result every time,
    // so the finished pictures are kept (most recently used first) and drawn as plain 1:1 copies.
    private static final class Baked { BufferedImage src, out; }
    private static final java.util.LinkedHashMap<String, Baked> BAKED = new java.util.LinkedHashMap<String, Baked>(64, 0.75f, true) {
        private long px;
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Baked> e) {
            px = 0; for (Baked b : values()) px += (long) b.out.getWidth() * b.out.getHeight();
            return size() > 48 || (px > 24_000_000L && size() > 1);
        }
    };

    /** Forgets the pre-drawn theme pictures (they are redrawn when next needed). */
    static void trimBaked() { BAKED.clear(); }

    /** A small pennant on a pole, the mark for a shared (Family Sharing) game. (x, y) is the foot of the pole; it is s tall. */
    static void flag(Graphics2D g, int x, int y, int s) {
        Object old = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c(acc));
        g.setStroke(new BasicStroke(Math.max(1.4f, s / 8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x, y, x, y - s);
        java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
        p.moveTo(x, y - s);
        p.lineTo(x + s * 0.85, y - s * 0.75);
        p.lineTo(x, y - s * 0.45);
        p.closePath();
        g.fill(p);
        g.setStroke(new BasicStroke(1f));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, old == null ? RenderingHints.VALUE_ANTIALIAS_DEFAULT : old);
    }

    /** A picture scaled and rounded to the size it is drawn at, cached by picture and size so scrolling does not rescale it every frame. */
    private static BufferedImage baked(BufferedImage img, String mode, int w, int h, float radius) {
        String key = System.identityHashCode(img) + "|" + mode + "|" + w + "x" + h + "|" + radius + "|" + (skin != null && skin.crisp);
        Baked b = BAKED.get(key);
        if (b != null && b.src == img) return b.out;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, skin != null && skin.crisp ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (radius > 0) { g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g2.setClip(new RR(0, 0, w, h, radius, radius)); }
        if ("stretch".equals(mode)) g2.drawImage(img, 0, 0, w, h, null);
        else {
            double sc = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight());
            int dw = (int) Math.ceil(img.getWidth() * sc), dh = (int) Math.ceil(img.getHeight() * sc);
            g2.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        }
        g2.dispose();
        b = new Baked(); b.src = img; b.out = out;
        BAKED.put(key, b);
        return out;
    }

    /** Draws a theme picture: cover (fills, cropping), tile, or stretch. radius > 0 rounds its corners. */
    static void paintImage(Graphics2D g, BufferedImage img, String mode, float alpha, int w, int h) { paintImage(g, img, mode, alpha, w, h, 0); }

    static void paintImage(Graphics2D g, BufferedImage img, String mode, float alpha, int w, int h, float radius) {
        if (img == null || w <= 0 || h <= 0) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        if ("tile".equals(mode)) {
            if (radius > 0) g2.clip(new RR(0, 0, w, h, radius, radius));
            for (int y = 0; y < h; y += img.getHeight()) for (int x = 0; x < w; x += img.getWidth()) g2.drawImage(img, x, y, null);
        } else if (w * (long) h <= 9_000_000L) g2.drawImage(baked(img, mode, w, h, radius), 0, 0, null);
        g2.dispose();
    }

    /** Draws a picture stretched in nine parts: the corners keep their size, the edges and the middle stretch. */
    static void nine(Graphics2D g, BufferedImage img, int[] sl, int x, int y, int w, int h) {
        int iw = img.getWidth(), ih = img.getHeight();
        int t = Math.min(sl[0], h / 2), r = Math.min(sl[1], w / 2), b = Math.min(sl[2], h / 2), l = Math.min(sl[3], w / 2);
        int st = sl[0], sr = sl[1], sb = sl[2], slf = sl[3];
        int[] sx = {0, slf, iw - sr, iw}, sy = {0, st, ih - sb, ih};
        int[] dx = {x, x + l, x + w - r, x + w}, dy = {y, y + t, y + h - b, y + h};
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
            if (dx[col + 1] <= dx[col] || dy[row + 1] <= dy[row] || sx[col + 1] <= sx[col] || sy[row + 1] <= sy[row]) continue;
            g.drawImage(img, dx[col], dy[row], dx[col + 1], dy[row + 1], sx[col], sy[row], sx[col + 1], sy[row + 1], null);
        }
    }

    /** True when the theme lets the page behind show through the game cards (so their pictures need an alpha channel). */
    static boolean seeThroughCards() { return skin != null && (skin.gameOpacity < 1f || skin.cardOpacity < 1f || skin.background != null); }

    /**
     * With a theme picture behind the window, panels that just painted the plain page colour stop doing so, so the picture shows.
     * Panels with their own colours (cards, fields) are left alone.
     */
    static void seeThrough(Component c) {
        if (skin == null || skin.background == null) return;
        if (c instanceof JComponent) {
            JComponent j = (JComponent) c;
            Color b = j.getBackground();
            if (j.isOpaque() && b != null && (b.getRGB() & 0xffffff) == bg && !(j instanceof javax.swing.text.JTextComponent) && !(j instanceof AbstractButton) && !(j instanceof JComboBox) && !(j instanceof JMenuItem)) j.setOpaque(false);
        }
        if (c instanceof Container) for (Component k : ((Container) c).getComponents()) seeThrough(k);
    }

    /** The theme's frame drawn over a finished picture (game cards); nothing for the built-in look. */
    static void cardFrame(Graphics2D g, float x, float y, float w, float h) {
        Skin k = skin;
        if (k != null && k.cardFrame != null) nine(g, k.cardFrame, k.cardFrameSlice, Math.round(x), Math.round(y), Math.round(w), Math.round(h));
        if (k == null) return;
        String fs = k.cardFrameStyle.isEmpty() ? k.frame : k.cardFrameStyle;
        if ("none".equals(fs)) return;
        if (!("double".equals(fs) || "bevel".equals(fs) || "win95".equals(fs) || "sunken".equals(fs) || k.borderWidth > 1f)) return;
        aa(g);
        edge(g, x, y, w, h, 16, k.border != null ? k.border : line, Math.max(1f, k.borderWidth), fs);
    }

    /** The frame of a window (the Sheet): same rules as panels, drawn over its content. */
    static void windowFrame(Graphics2D g, float w, float h, float r) {
        Skin k = skin;
        if (k == null) { g.setColor(c(line)); g.draw(new RR(0.5f, 0.5f, w - 1, h - 1, r, r)); return; }
        if ("none".equals(k.frame)) return;
        edge(g, 0, 0, w - k.shadowDx, h - k.shadowDy, r, k.border != null ? k.border : line, Math.max(1f, k.borderWidth), k.frame);
    }

    /** Draws a panel (card, window, button base) the way the theme wants: shadow, fill and frame. */
    static void chrome(Graphics2D g, float x, float y, float w, float h, float r, int fill, int edge, boolean outline) {
        Skin k = skin;
        if (k == null) {
            g.setColor(c(fill));
            g.fill(new RR(x, y, w, h, r, r));
            if (outline) { g.setColor(c(edge)); g.draw(new RR(x + 0.5f, y + 0.5f, w - 1, h - 1, r, r)); }
            return;
        }
        float sw = w - k.shadowDx, sh = h - k.shadowDy;
        Composite keep = g.getComposite();
        if (k.cardOpacity < 1f) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, k.cardOpacity));
        if (k.shadowDx > 0 || k.shadowDy > 0) { g.setColor(c(k.shadowColor != null ? k.shadowColor : 0x000000)); g.fill(new RR(x + k.shadowDx, y + k.shadowDy, sw, sh, r, r)); }
        g.setColor(c(fill));
        g.fill(new RR(x, y, sw, sh, r, r));
        g.setComposite(keep);
        if (k.cardBackground != null) {                                  // a picture inside the panel, under its content
            Graphics2D gb = (Graphics2D) g.create();
            gb.translate(x, y);
            paintImage(gb, k.cardBackground, k.cardBackgroundMode, k.cardBackgroundAlpha, Math.round(sw), Math.round(sh), r);
            gb.dispose();
        }
        if (outline) edge(g, x, y, sw, sh, r, k.border != null ? k.border : edge, Math.max(1f, k.borderWidth), k.frame);
    }

    /** Draws a button's body for the theme's button style. `pressed` and `hover` come from the button. */
    static void buttonBody(Graphics2D g, int w, int h, int base, boolean pressed, boolean hover, boolean enabled) {
        String st = skin == null ? "flat" : skin.buttons;
        int fill = !enabled ? ThemeMath.mix(base, bg, 0.55) : pressed ? ThemeMath.mix(base, 0x000000, 0.2) : hover ? ThemeMath.mix(base, 0xFFFFFF, light ? 0.1 : 0.12) : base;
        switch (st) {
            case "bevel": {
                g.setColor(c(fill));
                g.fillRect(0, 0, w, h);
                int hi = ThemeMath.mix(fill, 0xFFFFFF, 0.6), lo = ThemeMath.mix(fill, 0x000000, 0.55);
                g.setColor(c(pressed ? lo : hi)); g.fillRect(0, 0, w, 2); g.fillRect(0, 0, 2, h);
                g.setColor(c(pressed ? hi : lo)); g.fillRect(0, h - 2, w, 2); g.fillRect(w - 2, 0, 2, h);
                break;
            }
            case "win95": {
                g.setColor(c(fill));
                g.fillRect(0, 0, w, h);
                bevel(g, 0, 0, w, h, !pressed);
                break;
            }
            case "gradient": {
                int top = ThemeMath.mix(fill, 0xFFFFFF, pressed ? 0.0 : 0.7), bot = ThemeMath.mix(fill, pressed ? 0xFFFFFF : 0x000000, pressed ? 0.35 : 0.12);
                g.setPaint(new GradientPaint(0, 0, c(top), 0, h, c(bot)));
                g.fill(new RR(0, 0, w, h, 8, 8));
                g.setStroke(new BasicStroke(1f));
                if ((hover || pressed) && enabled && skin.hover != null) {
                    g.setColor(c(skin.hover));
                    g.draw(new RR(1.5f, 1.5f, w - 3, h - 3, 6, 6));
                    g.draw(new RR(2.5f, 2.5f, w - 5, h - 5, 5, 5));
                }
                g.setColor(c(enabled ? (skin.buttonBorder != null ? skin.buttonBorder : line) : ThemeMath.mix(line, bg, 0.4)));
                g.draw(new RR(0.5f, 0.5f, w - 1, h - 1, 8, 8));
                break;
            }
            case "shadow": {
                int d = pressed ? 0 : Math.max(2, Math.round(3 * scale));
                g.setColor(c(skin.shadowColor != null ? skin.shadowColor : 0x000000));
                if (!pressed) g.fillRect(d, d, w - d, h - d);
                g.setColor(c(fill));
                g.fillRect(pressed ? d : 0, pressed ? d : 0, w - Math.max(2, Math.round(3 * scale)), h - Math.max(2, Math.round(3 * scale)));
                break;
            }
            case "outline": {
                if (hover || pressed) { g.setColor(c(ThemeMath.mix(bg, base, 0.25))); g.fillRect(0, 0, w, h); }
                g.setColor(c(enabled ? base : muted));
                g.setStroke(new BasicStroke(Math.max(1f, skin.borderWidth)));
                g.drawRect(0, 0, w - 1, h - 1);
                break;
            }
            case "text": {
                if (hover || pressed) { g.setColor(c(base)); g.fillRect(0, 0, w, h); }
                break;
            }
            default: {
                g.setColor(c(fill));
                g.fill(new RR(0, 0, w, h, 12, 12));
            }
        }
    }

    // ---- parts ----------------------------------------------------------------------------------


    /** A rounded panel on the card colour. */
    static class Card extends JPanel {
        private final int radius;
        private final boolean outline;
        Card(LayoutManager lm, int pad) { this(lm, pad, 14, true); }
        Card(LayoutManager lm, int pad, int radius, boolean outline) {
            super(lm);
            this.radius = radius;
            this.outline = outline;
            setOpaque(false);
            int fp = framePad();
            setBorder(BorderFactory.createEmptyBorder(pad + fp, pad + fp, pad + fp + shadowY(), pad + fp + shadowX()));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            chrome(g, 0, 0, getWidth(), getHeight(), radius, card, line, outline);
            g.dispose();
        }
    }

    /** A button in the theme's style. */
    static JButton button(String label, boolean primary, ActionListener l) {
        JButton b = new JButton(label) {
            private String shown() { return skin == null || "%s".equals(skin.buttonFormat) ? tc(getText()) : String.format(skin.buttonFormat, tc(getText())); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                aa(g);
                int base = primary ? acc : chip;
                buttonBody(g, getWidth(), getHeight(), base, getModel().isPressed(), getModel().isRollover() && motionOn("hover"), isEnabled());
                String st = skin == null ? "flat" : skin.buttons;
                boolean inverted = ("text".equals(st) || "outline".equals(st)) && (getModel().isRollover() || getModel().isPressed()) && isEnabled();
                String t = shown();
                g.setFont(safe(getFont(), t));
                int fg = !isEnabled() ? muted : ("text".equals(st) || "outline".equals(st)) ? (inverted ? (primary ? onAcc : bg) : primary ? acc : (onChip >= 0 ? onChip : text)) : primary ? onAcc : (onChip >= 0 ? onChip : text);
                if ("outline".equals(st) && inverted) fg = text;
                g.setColor(c(fg));
                FontMetrics fm = g.getFontMetrics();
                int off = "shadow".equals(st) ? -Math.max(1, Math.round(1.5f * scale)) : ("win95".equals(st) && getModel().isPressed() ? 1 : 0);
                int push = "shadow".equals(st) && getModel().isPressed() ? Math.max(2, Math.round(3 * scale)) : 0;
                g.drawString(t, (getWidth() - fm.stringWidth(t)) / 2 + off + push, (getHeight() - fm.getHeight()) / 2 + fm.getAscent() + off + push);
                g.dispose();
            }
            @Override public Dimension getPreferredSize() {
                FontMetrics fm = getFontMetrics(safe(getFont(), shown()));
                return new Dimension(fm.stringWidth(shown()) + 30, Math.round(36 * scale));
            }
        };
        b.setFont(f(13, true));
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(l);
        return b;
    }

    /** A progress bar with a rounded track. */
    static class Bar extends JComponent {
        double frac;
        int color = -1, h;
        boolean startupOnly;               // true: fills with the intro only the first time (start-up), never on later page changes
        Bar(double frac, int h) { this.frac = frac; this.h = h; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(80, h); }
        @Override public Dimension getMinimumSize() { return new Dimension(20, h); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            double fr = Math.max(0, Math.min(1, frac)) * (startupOnly && introRuns > 1 ? 1 : intro);
            int colour = color == -1 ? acc : color;
            if (skin != null && "sunken".equals(skin.fields) && getWidth() > 6 && h > 6) {
                g.setColor(c(track));
                g.fillRect(0, 0, getWidth(), h);
                bevel(g, 0, 0, getWidth(), h, false);
                g.translate(2, 2);
                g.setClip(0, 0, getWidth() - 4, h - 4);
                int cell = Math.max(6, Math.round((h - 4) * 0.8f)), gp = 2, n = Math.max(1, (getWidth() - 4) / (cell + gp));
                int lit = (int) Math.round(n * fr);
                for (int i = 0; i < lit; i++) { g.setColor(c(colour)); g.fillRect(i * (cell + gp), 0, cell, h - 4); }
                g.dispose();
                return;
            }
            if (skin != null && "blocks".equals(skin.bars)) {
                int cell = Math.max(6, Math.round(h * 0.9f)), gap = Math.max(1, cell / 6), n = Math.max(1, getWidth() / (cell + gap));
                int lit = (int) Math.round(n * fr);
                for (int i = 0; i < n; i++) { g.setColor(c(i < lit ? colour : track)); g.fillRect(i * (cell + gap), 0, cell, h); }
            } else {
                g.setColor(c(track));
                if (skin != null && "square".equals(skin.bars)) g.fillRect(0, 0, getWidth(), h); else g.fill(new RR(0, 0, getWidth(), h, h, h));
                int w = (int) Math.round(getWidth() * fr);
                if (w > 0) { g.setColor(c(colour)); if (skin != null && "square".equals(skin.bars)) g.fillRect(0, 0, Math.max(w, 1), h); else g.fill(new RR(0, 0, Math.max(w, h), h, h, h)); }
            }
            g.dispose();
        }
    }

    /** A round badge: coloured and lit when earned, grey with a progress ring when not. */
    static class BadgeIcon extends JComponent {
        final Badges.Badge b;
        final int size;
        BadgeIcon(Badges.Badge b, int size) { this.b = b; this.size = size; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(size, size); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int pad = 3, d = size - pad * 2;
            Color col = c(b.color);
            if (b.earned) {
                g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 60));
                g.fillOval(0, 0, size, size);
                g.setColor(col);
                g.fillOval(pad, pad, d, d);
                g.setColor(new Color(255, 255, 255, 70));
                g.setStroke(new BasicStroke(2f));
                g.drawOval(pad + 3, pad + 3, d - 6, d - 6);
            } else {
                g.setColor(c(track));
                g.fillOval(pad, pad, d, d);
                g.setColor(c(line));
                g.setStroke(new BasicStroke(3f));
                g.drawOval(pad, pad, d, d);
                g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 200));
                g.draw(new Arc2D.Double(pad, pad, d, d, 90, -360 * b.frac(), Arc2D.OPEN));
            }
            String t = b.icon;
            float fs = Math.max(9, size / 4.2f);
            g.setFont(safe(f(fs, true).deriveFont(Font.BOLD), t));
            FontMetrics fm = g.getFontMetrics();
            while (fs > 7 && fm.stringWidth(t) > d * 0.78) { fs -= 0.5f; g.setFont(safe(f(fs, true).deriveFont(Font.BOLD), t)); fm = g.getFontMetrics(); }     // long labels like 2.5Kh stay inside the circle
            g.setColor(b.earned ? c(ThemeMath.onAccent(col.getRGB() & 0xFFFFFF)) : c(muted));
            g.drawString(t, (size - fm.stringWidth(t)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    /** A scroll pane without a border and with the program's scroll bar. */
    static JScrollPane scroll(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(c(bg));
        sp.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);   // redraw fully when scrolling: no ghost images left behind
        bar(sp);
        smooth(sp);
        return sp;
    }

    /** Gives any scroll pane the program's scroll bars, so every menu and list looks the same. */
    static void bar(JScrollPane sp) {
        for (JScrollBar b : new JScrollBar[]{sp.getVerticalScrollBar(), sp.getHorizontalScrollBar()}) {
            boolean classic = skin != null && "classic".equals(skin.scrollbars);
            b.setUI(classic ? new ClassicBar() : new ThinBar());
            b.setOpaque(classic);
            b.setPreferredSize(classic ? new Dimension(17, 17) : new Dimension(12, 12));
        }
        sp.getHorizontalScrollBar().setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));       // a pointer for the bar's own direction (a card's edge pointer must not leak onto it)
        sp.getVerticalScrollBar().setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setCorner(JScrollPane.LOWER_RIGHT_CORNER, corner());
    }

    /** A scroll pane that is never taller than max pixels: longer content scrolls inside it. It sits on a card, so it is see-through. */
    static JScrollPane scrollCapped(Component view, final int max) {
        JScrollPane sp = new JScrollPane(view) {
            @Override public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width, Math.min(d.height, max));
            }
        };
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        bar(sp);
        smooth(sp);
        return sp;
    }

    /** One line of text that, when too long for its space, ends in "..." and slides along to show the rest while the pointer is over it. */
    static final class Marquee extends JComponent {
        private final String text;
        private int offset, wait;
        private final javax.swing.Timer timer;
        Marquee(String t, float size, int color, boolean bold) {
            text = t == null ? "" : t;
            setFont(safe(f(size, bold), text));
            setForeground(c(color));
            setOpaque(false);
            timer = new javax.swing.Timer(30, e -> {
                int max = textW() - getWidth() + 4;
                if (max <= 0) { stop(); return; }
                if (wait > 0) { wait--; return; }
                if (offset < max) { offset = Math.min(max, offset + 2); repaint(); }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { if (textW() > getWidth()) { if (!motionOn("hover")) { offset = textW() - getWidth() + 4; repaint(); } else { wait = 8; timer.start(); } } }
                @Override public void mouseExited(MouseEvent e) { stop(); }
            });
        }
        private void stop() { timer.stop(); offset = 0; repaint(); }
        private int textW() { return getFontMetrics(getFont()).stringWidth(text); }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }
        @Override public Dimension getPreferredSize() { FontMetrics fm = getFontMetrics(getFont()); return new Dimension(fm.stringWidth(text) + 2, fm.getHeight() + 2); }
        @Override public Dimension getMinimumSize() { return new Dimension(0, getPreferredSize().height); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setFont(getFont());
            g.setColor(getForeground());
            FontMetrics fm = g.getFontMetrics();
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            int w = getWidth();
            if (fm.stringWidth(text) <= w) g.drawString(text, 0, y);
            else if (timer.isRunning()) { g.clipRect(0, 0, w, getHeight()); g.drawString(text, -offset, y); }
            else {
                String s = text;
                while (s.length() > 1 && fm.stringWidth(s + "\u2026") > w) s = s.substring(0, s.length() - 1);
                g.drawString(s + "\u2026", 0, y);
            }
            g.dispose();
        }
    }

    // ---- right-click and drop-down menus ---------------------------------------------------------

    /** A menu in the program's own style: card colour, thin outline, roomy rows with a soft highlight. */
    static JPopupMenu popup() {
        JPopupMenu m = new JPopupMenu();
        m.setBackground(c(card));
        m.setOpaque(true);
        if (skin != null && "win95".equals(skin.frame)) m.setBorder(BorderFactory.createCompoundBorder(new BevelBorder(true), BorderFactory.createEmptyBorder(2, 2, 2, 2)));
        else m.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(c(line), 1), BorderFactory.createEmptyBorder(6, 6, 6, 6)));
        return m;
    }

    /** One row of a menu. */
    static JMenuItem menuItem(JPopupMenu m, String label, java.awt.event.ActionListener l) { return menuItem(m, label, null, false, l); }

    /** One row of a menu with a small picture before the text; `big` makes a roomy row (the Start menu). */
    static JMenuItem menuItem(JPopupMenu m, String label, final BufferedImage icon, final boolean big, java.awt.event.ActionListener l) {
        final float fs = big ? 15 : 13;
        final int rowH = Math.round((big ? 42 : 32) * scale), ic = Math.round(26 * scale);
        JMenuItem it = new JMenuItem(label) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                aa(g);
                boolean lit = isArmed() || isSelected();
                boolean solid = skin != null && skin.sel != null;
                if (lit && isEnabled()) { g.setColor(c(solid ? selBg : ThemeMath.mix(card, acc, 0.22))); g.fill(solid ? new RR(0, 0, getWidth(), getHeight(), 2, 2) : new RR(0, 0, getWidth(), getHeight(), 10, 10)); }
                int x = 14;
                if (icon != null) {
                    int ih = ic, iw = Math.max(1, icon.getWidth() * ih / icon.getHeight());
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(icon, 10, (getHeight() - ih) / 2, iw, ih, null);
                    x = 10 + ic + 12;
                }
                g.setFont(safe(f(fs, false), getText()));
                g.setColor(c(!isEnabled() ? muted : lit && solid ? selFg : text));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(getText(), x, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g.dispose();
            }
            @Override public Dimension getPreferredSize() {
                FontMetrics fm = getFontMetrics(f(fs, false));
                return new Dimension(fm.stringWidth(getText()) + 34 + (icon != null ? ic + 8 : 0) + (big ? 40 : 0), rowH);
            }
        };
        it.setOpaque(false);
        it.setBorderPainted(false);
        it.setFocusPainted(false);
        it.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (l != null) it.addActionListener(l);
        m.add(it);
        return it;
    }

    /** A thin divider between groups of rows. */
    static void menuSeparator(JPopupMenu m) {
        JPopupMenu.Separator sp = new JPopupMenu.Separator() {
            @Override protected void paintComponent(Graphics g) { g.setColor(c(line)); g.fillRect(6, getHeight() / 2, getWidth() - 12, 1); }
            @Override public Dimension getPreferredSize() { return new Dimension(10, 11); }
        };
        m.add(sp);
    }

    /** Wrapping text that takes the full width it is given and re-wraps when the width changes (plain text, no markup). */
    static JComponent wrapped(String body, float size, int colour) {
        return new WrapText(body, size, colour, false);
    }

    /** The same, with every line centred. */
    /** Puts wrapping text in the middle of a GridBag panel at the panel's full width (without this it is as narrow as one word, a column of single words). */
    static void centreIn(JPanel p, JComponent text) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = 0; g.weightx = 1; g.weighty = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.CENTER;
        p.add(text, g);
    }

    static JComponent wrappedCentered(String body, float size, int colour, boolean bold) {
        return new WrapText(body, size, colour, true, bold);
    }

    static JComponent wrappedCentered(String body, float size, int colour) {
        return new WrapText(body, size, colour, true);
    }

    private static final class WrapText extends JComponent {
        private final String text;
        private final Font font;
        private final int colour;
        private final boolean centre;
        private java.util.List<String> lines = new java.util.ArrayList<>();
        private int laidFor = -1;
        private int reported = -1;      // how many lines the layout was last told this text needs

        WrapText(String text, float size, int colour, boolean centre) { this(text, size, colour, centre, false); }

        WrapText(String text, float size, int colour, boolean centre, boolean bold) {
            this.centre = centre;
            this.text = text == null ? "" : text;
            this.font = f(size, bold);
            this.colour = colour;
            setFont(font);
            setOpaque(false);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) {
                    wrap(getWidth());
                    if (lines.size() != reported) revalidate();       // the height the layout last asked for is out of date
                    repaint();
                }
            });
        }

        private void wrap(int w) {
            if (w == laidFor) return;
            laidFor = w;
            lines = new java.util.ArrayList<>();
            FontMetrics fm = getFontMetrics(font);
            int max = Math.max(40, w);
            for (String para : text.split("\n", -1)) {
                StringBuilder cur = new StringBuilder();
                for (String word : para.split(" ")) {
                    String tryIt = cur.length() == 0 ? word : cur + " " + word;
                    if (cur.length() > 0 && fm.stringWidth(tryIt) > max) { lines.add(cur.toString()); cur = new StringBuilder(word); }
                    else cur = new StringBuilder(tryIt);
                }
                lines.add(cur.toString());
            }
        }

        private int lineH() { return getFontMetrics(font).getHeight() + 2; }

        @Override public Dimension getPreferredSize() {
            wrap(getWidth() > 0 ? getWidth() : 400);
            reported = lines.size();
            return new Dimension(getWidth() > 0 ? getWidth() : 400, lines.size() * lineH());
        }
        @Override public Dimension getMinimumSize() { return new Dimension(40, getPreferredSize().height); }
        @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }

        @Override protected void paintComponent(Graphics g0) {
            wrap(getWidth());
            if (reported >= 0 && lines.size() != reported) SwingUtilities.invokeLater(this::revalidate);
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setFont(safe(font, text));
            g.setColor(c(colour));
            FontMetrics fm = g.getFontMetrics();
            int y = fm.getAscent() + 1;
            for (String line : lines) { g.drawString(line, centre ? Math.max(0, (getWidth() - fm.stringWidth(line)) / 2) : 0, y); y += lineH(); }
            g.dispose();
        }
    }

    /** Mouse wheel scrolling that glides to its target instead of jumping a row at a time. */
    private static void smooth(final JScrollPane sp) {
        sp.setWheelScrollingEnabled(false);
        final JScrollBar bar = sp.getVerticalScrollBar();
        final double[] target = {0};
        final javax.swing.Timer anim = new javax.swing.Timer(12, null);
        anim.addActionListener(e -> {
            double diff = target[0] - bar.getValue();
            if (Math.abs(diff) < 1) { bar.setValue((int) Math.round(target[0])); anim.stop(); return; }
            bar.setValue(bar.getValue() + (int) (Math.abs(diff) < 4 ? Math.signum(diff) : Math.round(diff * 0.28)));
        });
        sp.addMouseWheelListener(ev -> {
            int max = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
            double from = anim.isRunning() ? target[0] : bar.getValue();
            double to = Math.max(0, Math.min(max, from + ev.getPreciseWheelRotation() * 72 * Math.max(1f, scale)));
            if (to == from || max == 0) {                                   // nothing more to scroll here: let the pane around it have the wheel
                java.awt.Container up = SwingUtilities.getAncestorOfClass(JScrollPane.class, sp);
                if (up != null) up.dispatchEvent(SwingUtilities.convertMouseEvent(sp, ev, up));
                return;
            }
            target[0] = to;
            if (!motionOn("scroll")) { bar.setValue((int) Math.round(to)); return; }
            if (!anim.isRunning()) anim.start();
        });
    }

    private static JComponent corner() { JPanel p = new JPanel(); p.setBackground(c(bg)); return p; }

    /** The scroll bar used everywhere: a faint groove with a rounded handle that widens and takes the accent colour as you use it. */
    static final class ThinBar extends BasicScrollBarUI {
        @Override protected void configureScrollBarColors() { thumbColor = c(chip); trackColor = c(bg); }
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        @Override protected Dimension getMinimumThumbSize() { return new Dimension(28, 28); }
        private JButton zero() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
        private static Color alpha(int rgb, int a) { Color k = c(rgb); return new Color(k.getRed(), k.getGreen(), k.getBlue(), a); }
        @Override protected void paintTrack(Graphics g0, JComponent comp, Rectangle r) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setColor(alpha(line, 110));
            boolean v = scrollbar.getOrientation() == Adjustable.VERTICAL;
            int w = 4;
            if (v) g.fill(new RR(r.x + (r.width - w) / 2f, r.y + 2, w, Math.max(0, r.height - 4), w, w));
            else g.fill(new RR(r.x + 2, r.y + (r.height - w) / 2f, Math.max(0, r.width - 4), w, w, w));
            g.dispose();
        }
        @Override protected void paintThumb(Graphics g0, JComponent comp, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            boolean on = isDragging, over = isThumbRollover();
            int w = on || over ? 8 : 6;
            g.setColor(c(on ? acc : over ? ThemeMath.mix(muted, acc, 0.45) : ThemeMath.mix(chip, muted, 0.45)));
            boolean v = scrollbar.getOrientation() == Adjustable.VERTICAL;
            if (v) g.fill(new RR(r.x + (r.width - w) / 2f, r.y + 1, w, Math.max(0, r.height - 2), w, w));
            else g.fill(new RR(r.x + 1, r.y + (r.height - w) / 2f, Math.max(0, r.width - 2), w, w, w));
            g.dispose();
        }
    }

    /** The classic scroll bar: arrow buttons at both ends, a dotted track and a raised thumb. */
    static final class ClassicBar extends BasicScrollBarUI {
        @Override protected void configureScrollBarColors() { thumbColor = c(card); trackColor = c(ThemeMath.mix(card, 0xFFFFFF, 0.5)); }
        @Override protected Dimension getMinimumThumbSize() { return new Dimension(17, 17); }
        @Override protected JButton createDecreaseButton(int o) { return arrow(o); }
        @Override protected JButton createIncreaseButton(int o) { return arrow(o); }
        private JButton arrow(final int dir) {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setColor(c(card));
                    g.fillRect(0, 0, getWidth(), getHeight());
                    bevel(g, 0, 0, getWidth(), getHeight(), !getModel().isPressed());
                    g.setColor(c(scrollbar.isEnabled() ? fieldFg() : muted));
                    int cx = getWidth() / 2 + (getModel().isPressed() ? 1 : 0), cy = getHeight() / 2 + (getModel().isPressed() ? 1 : 0);
                    int[] xs, ys;
                    switch (dir) {
                        case NORTH: xs = new int[]{cx - 4, cx + 4, cx}; ys = new int[]{cy + 2, cy + 2, cy - 2}; break;
                        case SOUTH: xs = new int[]{cx - 4, cx + 4, cx}; ys = new int[]{cy - 2, cy - 2, cy + 2}; break;
                        case WEST: xs = new int[]{cx + 2, cx + 2, cx - 2}; ys = new int[]{cy - 4, cy + 4, cy}; break;
                        default: xs = new int[]{cx - 2, cx - 2, cx + 2}; ys = new int[]{cy - 4, cy + 4, cy}; break;
                    }
                    g.fillPolygon(xs, ys, 3);
                    g.dispose();
                }
            };
            b.setPreferredSize(new Dimension(17, 17));
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setFocusPainted(false);
            return b;
        }
        @Override protected void paintTrack(Graphics g0, JComponent comp, Rectangle r) {
            Graphics2D g = (Graphics2D) g0.create();
            java.awt.image.BufferedImage tile = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
            int lo = card, hi = 0xFFFFFF;
            tile.setRGB(0, 0, hi); tile.setRGB(1, 1, hi); tile.setRGB(1, 0, lo); tile.setRGB(0, 1, lo);
            g.setPaint(new TexturePaint(tile, new Rectangle(0, 0, 2, 2)));
            g.fillRect(r.x, r.y, r.width, r.height);
            g.dispose();
        }
        @Override protected void paintThumb(Graphics g0, JComponent comp, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setColor(c(card));
            g.fillRect(r.x, r.y, r.width, r.height);
            bevel(g, r.x, r.y, r.width, r.height, true);
            g.dispose();
        }
    }

    /** A sidebar entry: highlighted when selected. */
    static class Nav extends JComponent {
        final String label;
        final String id;
        boolean selected, hover, dragging;
        /** Called while this button is dragged (with the pointer's position in this button) and when it is dropped. */
        java.util.function.Consumer<MouseEvent> onDrag;
        Runnable onDrop;
        Nav(String id, String label, Runnable onClick) {
            this.id = id;
            this.label = label;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter m = new MouseAdapter() {
                int pressY;
                @Override public void mousePressed(MouseEvent e) { pressY = e.getYOnScreen(); }
                @Override public void mouseReleased(MouseEvent e) {
                    if (dragging) { dragging = false; setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); repaint(); if (onDrop != null) onDrop.run(); }
                    else if (SwingUtilities.isLeftMouseButton(e) && contains(e.getPoint())) onClick.run();
                }
                @Override public void mouseDragged(MouseEvent e) {
                    if (!dragging && Math.abs(e.getYOnScreen() - pressY) < 6) return;
                    if (!dragging) { dragging = true; setCursor(Cursor.getPredefinedCursor(horizontal ? Cursor.E_RESIZE_CURSOR : Cursor.N_RESIZE_CURSOR)); repaint(); }
                    if (onDrag != null) onDrag.accept(e);
                }
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
        }
        /** True when the menu runs along an edge: the buttons are as wide as their words. */
        boolean horizontal;
        private float fontSize() { return horizontal ? NAV_ROW_SIZE : 14; }
        @Override public Dimension getPreferredSize() {
            int extra = skin != null && skin.navIcons.get(id) != null ? Math.round(20 * scale) + 9 : 0;
            if (horizontal) return new Dimension(getFontMetrics(f(NAV_ROW_SIZE, true)).stringWidth(tc(label)) + 24 + extra, Math.max(Math.round(38 * scale), getFontMetrics(f(NAV_ROW_SIZE, true)).getHeight() + 14));
            return new Dimension(180, Math.round(38 * scale));
        }
        @Override public Dimension getMaximumSize() { return horizontal ? getPreferredSize() : new Dimension(Integer.MAX_VALUE, Math.round(38 * scale)); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            String style = skin == null ? "pill" : skin.nav;
            int fg = selected ? text : muted;
            String shown = tc(label);
            int tx = 18;
            BufferedImage ic = skin == null ? null : skin.navIcons.get(id);
            int isz = Math.round(20 * scale);
            if (ic != null) tx = 12 + isz + 9;
            switch (style) {
                case "invert":
                    if (selected) { g.setColor(c(text)); g.fillRect(0, 0, getWidth(), getHeight()); fg = side; }
                    else if (hover || dragging) { g.setColor(c(ThemeMath.mix(side, text, 0.25))); g.fillRect(0, 0, getWidth(), getHeight()); fg = text; }
                    break;
                case "bar":
                    if (selected) { g.setColor(c(ThemeMath.mix(side, acc, 0.22))); g.fillRect(0, 0, getWidth(), getHeight()); g.setColor(c(acc)); g.fillRect(0, 0, 4, getHeight()); }
                    else if (hover || dragging) { g.setColor(c(ThemeMath.mix(side, text, 0.1))); g.fillRect(0, 0, getWidth(), getHeight()); }
                    break;
                case "select":
                    if (selected) { g.setColor(c(selBg)); g.fill(new RR(0, 0, getWidth(), getHeight(), 6, 6)); fg = selFg; }
                    else fg = text;
                    break;
                case "marker":
                    if (hover || dragging) fg = text;
                    if (selected) { g.setFont(f(14, true)); g.setColor(c(acc)); g.drawString("\u25ba", 4, (getHeight() - g.getFontMetrics().getHeight()) / 2 + g.getFontMetrics().getAscent()); fg = acc; }
                    break;
                default:
                    if (selected) { g.setColor(c(ThemeMath.mix(side, acc, 0.22))); g.fill(new RR(0, 0, getWidth(), getHeight(), 12, 12)); }
                    else if (hover || dragging) { g.setColor(c(ThemeMath.mix(side, text, dragging ? 0.14 : 0.07))); g.fill(new RR(0, 0, getWidth(), getHeight(), 12, 12)); }
                    if (selected) { g.setColor(c(acc)); g.fill(new RR(0, 9 * scale, 4, getHeight() - 18 * scale, 4, 4)); }
            }
            if (ic != null) { g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC); g.drawImage(ic, 12, (getHeight() - isz) / 2, isz, isz, null); }
            float fs = fontSize();
            g.setFont(f(fs, selected));
            FontMetrics fm = g.getFontMetrics();
            if (horizontal) while (fs > 11 && fm.stringWidth(shown) > getWidth() - (ic != null ? isz + 9 : 0) - 8) { fs -= 1; g.setFont(f(fs, selected)); fm = g.getFontMetrics(); }      // a narrow window squeezes the menu: smaller words, never overlapping ones
            g.setColor(c(fg));
            if (horizontal) tx = (getWidth() - fm.stringWidth(shown) + (ic != null ? isz + 9 : 0)) / 2;
            g.drawString(shown, tx, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    /** The size of the words in a menu that runs along an edge: the same as the program name beside it. */
    static final float NAV_ROW_SIZE = 19;

    /** A thin vertical line between two buttons of a menu bar. */
    static JComponent navDivider() { return navDivider(26); }

    /** The same, h pixels tall (the longer one that sets the program name apart from the menu). */
    static JComponent navDivider(final int h) {
        JComponent d = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(9, Math.round(h * scale)); }
            @Override public Dimension getMaximumSize() { return getPreferredSize(); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setColor(c(skin != null && skin.border != null ? skin.border : line));
                g.fillRect(getWidth() / 2, 0, 1, getHeight());
                g.dispose();
            }
        };
        d.setAlignmentY(Component.CENTER_ALIGNMENT);
        return d;
    }

    /** Text field with padding and a thin outline. */
    static JTextField field(String value, int cols, boolean secret) {
        JTextField t = secret ? new JPasswordField(value, cols) : new JTextField(value, cols);
        t.setFont(f(13, false));
        t.setBorder(BorderFactory.createCompoundBorder(fieldBorder(), BorderFactory.createEmptyBorder(7, 9, 7, 9)));
        t.setBackground(c(fieldBg()));
        t.setForeground(c(fieldFg()));
        t.setCaretColor(c(fieldFg()));
        if (skin != null) { t.setCaret(new BlockCaret(skin.caret)); t.getCaret().setBlinkRate(skin.caretBlink); }
        return t;
    }

    /** Dresses a drop-down list in the theme colours with a flat arrow button. */
    static void style(JComboBox<?> box) {
        box.setFont(f(13, false));
        box.setBackground(c(fieldBg()));
        box.setForeground(c(fieldFg()));
        box.setBorder(fieldBorder());
        box.setFocusable(false);
        box.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override protected javax.swing.plaf.basic.ComboPopup createPopup() {
                return new javax.swing.plaf.basic.BasicComboPopup(comboBox) {
                    @Override protected JScrollPane createScroller() {
                        JScrollPane sp = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
                        sp.setBorder(BorderFactory.createEmptyBorder());
                        sp.getViewport().setBackground(c(card));
                        bar(sp);
                        return sp;
                    }
                };
            }
            @Override protected JButton createArrowButton() {
                JButton b = new JButton() {
                    @Override protected void paintComponent(Graphics g0) {
                        Graphics2D g = (Graphics2D) g0.create();
                        aa(g);
                        boolean classic = skin != null && "sunken".equals(skin.fields);
                        g.setColor(c(classic ? card : fieldBg()));
                        g.fillRect(0, 0, getWidth(), getHeight());
                        if (classic) bevel(g, 0, 0, getWidth(), getHeight(), !getModel().isPressed());
                        g.setColor(c(classic ? fieldFg() : muted));
                        int cx = getWidth() / 2, cy = getHeight() / 2;
                        g.fillPolygon(new int[]{cx - 5, cx + 5, cx}, new int[]{cy - 2, cy - 2, cy + 3}, 3);
                        g.dispose();
                    }
                };
                b.setBorder(BorderFactory.createEmptyBorder());
                b.setContentAreaFilled(false);
                b.setFocusPainted(false);
                b.setPreferredSize(new Dimension(24, 24));
                return b;
            }
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle r, boolean hasFocus) { g.setColor(c(fieldBg())); g.fillRect(r.x, r.y, r.width, r.height); }
        });
        box.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel lab = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                lab.setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
                lab.setBackground(c(sel ? selBg : fieldBg()));
                lab.setForeground(c(sel ? selFg : fieldFg()));
                return lab;
            }
        });
        box.setPreferredSize(new Dimension(Math.round(120 * scale), Math.round(36 * scale)));
    }

    /** Dresses a number box in the theme colours. */
    /** A rounded tick box: the accent colour with a drawn tick when on, a quiet outline when off. */
    /** A text cursor that can be a block or an underscore (some themes want that). */
    static final class BlockCaret extends javax.swing.text.DefaultCaret {
        private final String shape;
        BlockCaret(String shape) { this.shape = shape; }
        @Override protected synchronized void damage(Rectangle r) {
            if (r == null) return;
            x = r.x; y = r.y; width = Math.max(r.width, 14); height = r.height;
            repaint();
        }
        @Override public void paint(Graphics g) {
            if (!isVisible()) return;
            JTextComponent comp = getComponent();
            try {
                Rectangle r = comp.modelToView2D(getDot()).getBounds();
                FontMetrics fm = comp.getFontMetrics(comp.getFont());
                int w = Math.max(6, fm.charWidth('M'));
                g.setColor(comp.getCaretColor());
                if ("underscore".equals(shape)) g.fillRect(r.x, r.y + r.height - 3, w, 2);
                else if ("block".equals(shape)) { g.setXORMode(comp.getBackground()); g.fillRect(r.x, r.y, w, r.height); g.setPaintMode(); }
                else g.fillRect(r.x, r.y, 1, r.height);
            } catch (javax.swing.text.BadLocationException e) { /* no cursor this time */ }
        }
    }

    private static final class CheckIcon implements Icon {
        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 20; }
        @Override public void paintIcon(Component comp, Graphics g0, int x, int y) {
            AbstractButton b = (AbstractButton) comp;
            boolean on = b.isSelected(), enabled = b.isEnabled();
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.translate(x, y + 1);
            RoundRectangle2D.Float box = new RR(0.5f, 0.5f, 18, 18, 7, 7);
            if (skin != null && ("sunken".equals(skin.fields) || skin.field != null)) {          // a plain box on the field colour, with a tick
                boolean sunk = "sunken".equals(skin.fields);
                g.setColor(c(enabled ? fieldBg() : ThemeMath.mix(fieldBg(), bg, 0.4)));
                g.fillRect(0, 0, 19, 19);
                if (sunk) bevel(g, 0, 0, 19, 19, false); else { g.setColor(c(b.getModel().isRollover() ? acc : (skin.border != null ? skin.border : line))); g.drawRect(0, 0, 18, 18); }
                if (on) {
                    g.setColor(c(skin.tick != null ? skin.tick : fieldFg()));
                    g.setStroke(new BasicStroke(sunk ? 2f : 2.4f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
                    java.awt.geom.Path2D.Float tk = new java.awt.geom.Path2D.Float();
                    tk.moveTo(5, 9.5f); tk.lineTo(8, 12.5f); tk.lineTo(14, 5.5f);
                    g.draw(tk);
                }
                g.dispose();
                return;
            }
            if (on) {
                g.setColor(c(enabled ? acc : ThemeMath.mix(acc, bg, 0.55)));
                g.fill(box);
                g.setColor(c(onAcc));
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                java.awt.geom.Path2D.Float tick = new java.awt.geom.Path2D.Float();
                tick.moveTo(5, 9.8f); tick.lineTo(8.2f, 13); tick.lineTo(14, 6.2f);
                g.draw(tick);
            } else {
                g.setColor(c(ThemeMath.mix(card, bg, 0.4)));
                g.fill(box);
                g.setColor(c(b.getModel().isRollover() ? acc : line));
                g.setStroke(new BasicStroke(1.4f));
                g.draw(box);
            }
            g.dispose();
        }
    }

    static void spinner(JSpinner s) {
        for (Component k : s.getComponents()) if (k instanceof JButton) s.remove(k);       // no little up and down arrows: type the number
        JTextField tf = ((JSpinner.DefaultEditor) s.getEditor()).getTextField();
        tf.setBackground(c(card));
        tf.setForeground(c(text));
        tf.setCaretColor(c(text));
        tf.setFont(f(13, false));
        tf.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        s.setBorder(BorderFactory.createLineBorder(c(line)));
        s.setBackground(c(card));
    }

    // ---- backlog status colours (the default status colours) -------------------------------------

    static final String[] STATUS_WORDS = {"BACKLOG", "ACTIVE", "IDLE", "COMPLETED"};
    private static final String[] STATUS_DEFAULT = {"#f4cccc", "#d9ead3", "#ffe599", "#d9d2e9"};
    /** Pastels that differ in brightness and hue along the blue/orange axis, for the colour-blind modes. */
    private static final String[] STATUS_CB = {"#f5c28a", "#a9d4f5", "#fff3a0", "#d3c6ea"};

    /** Status word to #rrggbb. Starts as the built-in defaults; Settings change them. */
    static java.util.Map<String, String> statusColours(Store s) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < STATUS_WORDS.length; i++) m.put(STATUS_WORDS[i], skin != null && skin.status.containsKey(STATUS_WORDS[i]) ? skin.status.get(STATUS_WORDS[i]) : "off".equals(cb) ? STATUS_DEFAULT[i] : STATUS_CB[i]);
        for (String part : s.pref("status_colours", "").split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0 && ThemeMath.isHex(part.substring(eq + 1))) m.put(part.substring(0, eq).toUpperCase(Locale.ROOT), part.substring(eq + 1).toLowerCase(Locale.ROOT));
        }
        return m;
    }

    static void saveStatusColours(Store s, java.util.Map<String, String> m) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : m.entrySet()) { if (sb.length() > 0) sb.append(';'); sb.append(e.getKey()).append('=').append(e.getValue()); }
        s.setPref("status_colours", sb.toString());
    }

    /** A slim slider in the theme colours. `live` hears every change while you drag. */
    static class Slider extends JComponent {
        private final int min, max;
        private int value;
        private final java.util.function.IntConsumer live;
        Slider(int min, int max, int value, java.util.function.IntConsumer live) {
            this.min = min; this.max = max; this.value = Math.max(min, Math.min(max, value)); this.live = live;
            setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));          // moves left and right only
            MouseAdapter m = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { set(e.getX()); }
                @Override public void mouseDragged(MouseEvent e) { set(e.getX()); }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
        }
        private void set(int x) {
            int pad = 9;
            double f = Math.max(0, Math.min(1, (x - pad) / (double) Math.max(1, getWidth() - pad * 2)));
            int v = (int) Math.round(min + f * (max - min));
            if (v != value) { value = v; repaint(); live.accept(v); }
        }
        @Override public Dimension getPreferredSize() { return new Dimension(Math.round(150 * scale), Math.round(28 * scale)); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int pad = 9, cy = getHeight() / 2, w = getWidth() - pad * 2;
            g.setColor(c(track));
            g.fill(new RR(pad, cy - 3, w, 6, 6, 6));
            int tx = pad + (int) Math.round(w * (value - min) / (double) (max - min));
            g.setColor(c(acc));
            g.fill(new RR(pad, cy - 3, tx - pad, 6, 6, 6));
            g.setColor(c(text));
            g.fillOval(tx - 8, cy - 8, 16, 16);
            g.setColor(c(acc));
            g.fillOval(tx - 4, cy - 4, 8, 8);
            g.dispose();
        }
    }

    /** Bronze, silver, gold, platinum, diamond, then a bright violet for the rest. */
    private static final java.awt.image.BufferedImage[] TROPHIES = new java.awt.image.BufferedImage[6];

    /** The prestige trophy picture for a tier (1 Bronze ... 6 Mythic and above), or null if it is missing from the program. */
    static synchronized java.awt.image.BufferedImage trophy(int tier) {
        int i = Math.max(1, Math.min(6, tier)) - 1;
        if (TROPHIES[i] == null) {
            try (java.io.InputStream in = Look.class.getResourceAsStream("/prestige" + (i + 1) + ".png")) { if (in != null) TROPHIES[i] = javax.imageio.ImageIO.read(in); } catch (Exception e) { /* the star is used instead */ }
        }
        return TROPHIES[i];
    }

    /** A trophy picture (or a star when the picture is missing) at a square size; dim ones are faded and greyed to show they are not earned yet. */
    static JComponent trophyIcon(final int tier, final int size, final boolean earned) {
        return new JComponent() {
            { setOpaque(false); }
            @Override public Dimension getPreferredSize() { int s = Math.round(size * scale); return new Dimension(s, s); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                aa(g);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                java.awt.image.BufferedImage img = trophy(tier);
                int s = Math.min(getWidth(), getHeight());
                if (img != null) {
                    if (!earned) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
                    g.drawImage(earned ? img : grey(img), (getWidth() - s) / 2, (getHeight() - s) / 2, s, s, null);
                } else {
                    g.setFont(safe(f(s * 0.8f / scale, true), "\u2605"));
                    g.setColor(c(earned ? prestigeColour(tier) : muted));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString("\u2605", (getWidth() - fm.stringWidth("\u2605")) / 2, (getHeight() + fm.getAscent()) / 2 - 2);
                }
                g.dispose();
            }
        };
    }

    private static java.awt.image.BufferedImage grey(java.awt.image.BufferedImage in) {
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(in.getWidth(), in.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < in.getWidth(); x++) {
            int p = in.getRGB(x, y), a = p >>> 24, gr = (int) (0.3 * ((p >> 16) & 255) + 0.59 * ((p >> 8) & 255) + 0.11 * (p & 255));
            out.setRGB(x, y, (a << 24) | (gr << 16) | (gr << 8) | gr);
        }
        return out;
    }

    static int prestigeColour(int n) {
        int[] c = {0xcd7f32, 0xc0c6d0, 0xf2be3c, 0x78dcd7, 0x78aaff, 0xd282ff};
        return c[Math.max(0, Math.min(c.length - 1, n - 1))];
    }

    /** One colour picker (hue, saturation and brightness with a hex box) instead of the five tabs Swing ships with. Returns null if cancelled. */
    static Color pickColour(Component parent, String title, Color initial) { return pickColour(parent, title, initial, null); }

    /** `reset` is the colour the Reset button goes back to (the colour you started with when null). */
    static Color pickColour(Component parent, String title, Color initial, Color reset) {
        final JColorChooser cc = new JColorChooser(initial == null ? Color.WHITE : initial);
        javax.swing.colorchooser.AbstractColorChooserPanel keep = null;
        for (javax.swing.colorchooser.AbstractColorChooserPanel p : cc.getChooserPanels()) if (p.getDisplayName().toUpperCase(java.util.Locale.ROOT).contains("HSV")) keep = p;
        if (keep == null) for (javax.swing.colorchooser.AbstractColorChooserPanel p : cc.getChooserPanels()) if (p.getDisplayName().toUpperCase(java.util.Locale.ROOT).contains("RGB")) keep = p;
        for (javax.swing.colorchooser.AbstractColorChooserPanel p : cc.getChooserPanels()) if (p != keep) cc.removeChooserPanel(p);
        cc.setPreviewPanel(new JPanel());
        if (Sheet.frameOf(parent) != null) return Sheet.pickColour(parent, title, initial, reset);
        final Color[] out = {null};
        JDialog dlg = JColorChooser.createDialog(parent, title, true, cc, e -> out[0] = cc.getColor(), null);
        dlg.setVisible(true);
        return out[0];
    }

    // ---- intro animation: numbers count up, bars and rings fill when Profile, Statistics or Levels open ----

    /** 0 to 1, eased; read by bars, rings and counting numbers while they draw. 1 when nothing is playing. */
    static double intro = 1;
    static int introRuns;                // how many times an intro has started this session (the first one is start-up)
    private static javax.swing.Timer introTimer;

    static void playIntro(final Component... repaintMe) {
        if (!motionOn("intro")) { intro = 1; return; }
        if (introTimer != null) introTimer.stop();
        introRuns++;
        final long t0 = System.currentTimeMillis();
        intro = 0;
        introTimer = new javax.swing.Timer(16, e -> {
            double v = Math.min(1, (System.currentTimeMillis() - t0 - 180) / 900.0);   // a short pause lets the page slide in first
            intro = v <= 0 ? 0 : 1 - Math.pow(1 - v, 3);
            if (v >= 1) { intro = 1; ((javax.swing.Timer) e.getSource()).stop(); }
            for (Component c : repaintMe) if (c != null) c.repaint();
        });
        introTimer.start();
    }

    /** Stops any running intro and leaves everything fully drawn (for pages already seen this session). */
    static void endIntro() {
        if (introTimer != null) introTimer.stop();
        intro = 1;
    }

    /** A label whose numbers count up from zero while the intro plays. */
    static JLabel count(String text, float size, int colour, boolean bold) {
        final String full = text;
        JLabel l = new JLabel(text) {
            @Override public Dimension getPreferredSize() {       // always the size of the finished text, so nothing shifts while counting
                FontMetrics fm = getFontMetrics(getFont());
                return new Dimension(fm.stringWidth(full) + 2, fm.getHeight());
            }
            @Override protected void paintComponent(Graphics g) {
                String want = intro < 1 ? scaled(full, intro) : full;
                if (!getText().equals(want)) { putClientProperty("html.disable", Boolean.TRUE); super.setText(want); }
                super.paintComponent(g);
            }
        };
        l.setFont(f(size, bold));
        l.setForeground(c(colour));
        return l;
    }

    private static String scaled(String s, double k) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?").matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String n = m.group();
            int dot = n.indexOf('.');
            int dec = dot < 0 ? 0 : n.length() - dot - 1;
            double v;
            try { v = Double.parseDouble(n.replace(",", "")); } catch (NumberFormatException e) { m.appendReplacement(out, n); continue; }
            double now = v * k;
            String r = dec > 0 ? String.format("%." + dec + "f", now) : (n.contains(",") ? String.format("%,d", Math.round(now)) : String.valueOf(Math.round(now)));
            m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(r));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** A centred label of a fixed size that shrinks its text (then shortens it) to fit, so it never changes size or flickers. */
    static JLabel fit(final String text, final float size, int colour, final boolean bold, final int width) {
        JLabel l = new JLabel(text) {
            @Override public Dimension getPreferredSize() { return new Dimension(width, getFontMetrics(f(size, bold)).getHeight() + 2); }
            @Override public Dimension getMinimumSize() { return getPreferredSize(); }
            @Override public Dimension getMaximumSize() { return getPreferredSize(); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                aa(g);
                float s = size;
                Font ft = safe(f(s, bold), text);
                FontMetrics fm = g.getFontMetrics(ft);
                while (fm.stringWidth(text) > width && s > size - 2.5f) { s -= 0.5f; ft = safe(f(s, bold), text); fm = g.getFontMetrics(ft); }
                String t = text;
                boolean cut = false;
                while (t.length() > 3 && fm.stringWidth(t + (cut ? "\u2026" : "")) > width) { t = t.substring(0, t.length() - 1); cut = true; }
                if (cut) t += "\u2026";
                g.setFont(ft);
                g.setColor(getForeground());
                g.drawString(t, (getWidth() - fm.stringWidth(t)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g.dispose();
            }
        };
        l.setForeground(c(colour));
        return l;
    }

    static int parseHex(String hex) { return ThemeMath.isHex(hex) ? ThemeMath.parse(hex) : 0x4cc9b0; }
}
