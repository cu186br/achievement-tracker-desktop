package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A complete look for the program, read from a theme file (see docs/theme-reference.md).
 * Every field is optional: whatever a theme leaves out keeps the built-in look, so a theme can be three lines or three hundred.
 * A theme is plain data (colours, numbers, words, pictures, one font file, short sounds); it never runs code.
 */
final class Skin {
    static final int FORMAT = 1;
    static final int MAX_ASSET = 4 * 1024 * 1024;

    /** Where a theme's files come from: a folder, a .attheme (zip) file or the program itself. */
    interface Source { byte[] read(String path); }

    String id = "", name = "", author = "", description = "", version = "";
    String base = "dark";

    // ---- colours (null = keep the built-in one)
    Integer bg, side, card, text, muted, line, chip, onChip, track, accent, onAccent, good, bad, warn, border, sel, onSel;
    Integer field, onField, onTitle, taskbar, brandFill, onBrand, hover, buttonBorder, tick, tooltip, onTooltip, desktop, windowBorder;
    int[] bevel;                           // outer light, inner light, inner shadow, outer dark (for the raised and sunken frames)
    boolean accentLocked;
    Map<String, String> status = new HashMap<>();      // BACKLOG, ACTIVE, IDLE, COMPLETED -> #rrggbb

    // ---- shape
    float radius = 1f;                     // 0 = square corners; 1 = as built; 2 = rounder
    String frame = "round";                // panels and cards: round | line | double | bevel | win95 | none
    float borderWidth = 1f;
    int shadowDx, shadowDy;                // a hard drop shadow under panels and cards, in pixels
    Integer shadowColor;
    String buttons = "flat";               // flat | bevel | win95 | gradient | shadow | outline | text
    String buttonFormat = "%s";            // wraps every button label, for example "< %s >"
    boolean navInStart;                    // the pages are only in the Start menu (brandStyle button): no side menu is shown
    boolean navDividers;                   // a thin line between the buttons of a menu that runs along an edge
    String nav = "pill";                   // the sidebar's chosen item: pill | bar | invert | marker | select
    String bars = "round";                 // progress bars: round | square | blocks
    String titlebar = "plain";             // the header of windows (Sheet): plain | bar | double | gradient
    String header = "plain";               // the top bar of the main window: plain | titlebar (painted as a window title bar)
    int[] titleGradient;                   // colours of a title bar, evenly spaced (2 or more)
    String titleDirection = "horizontal";  // horizontal (left to right) | vertical (top to bottom)
    String fields = "line";                // text boxes, drop-downs, tick boxes: line | sunken
    String scrollbars = "thin";            // thin | classic (arrow buttons and a raised thumb)
    int[] sideGradient;                    // the sidebar's background, top to bottom
    String sideFrame = "none";             // none | sunken | raised around the sidebar
    String statusStyle = "plain";          // the bottom bar: plain | taskbar
    int[] taskbarGradient;                 // the taskbar, top to bottom
    String brandStyle = "text";            // the program name: text | button (a Start button that opens the page menu)
    boolean frameless;                     // hide the operating system's title bar and frame; the theme's own title bar (with window buttons) is drawn instead
    String window = "none";                // the main window on the desktop colour: none | raised | line
    int windowBorderWidth = 3;
    String closeLabel = "";                // text of the window close button (for example "x"); empty keeps "Close"
    String cardFrameStyle = "";            // frame drawn over game cards: empty = the panel frame
    String[] brand = null;                 // the two words at the top of the sidebar

    // ---- type
    List<String> fonts = new ArrayList<>();
    String fontFile = "";                  // a .ttf inside the theme
    float fontScale = 1f;
    String textCase = "none";              // none | upper | lower
    float tracking = 0f;
    boolean crisp = false;                 // no smoothing on text (for pixel fonts)
    boolean bold = true;                   // false: the program's bold text stays regular (some pixel fonts have no bold)
    String caret = "line";                 // line | block | underscore
    int caretBlink = 530;

    // ---- motion
    String startup = "";                  // boot: a typed boot log over the window at start-up
    String[] bootLines;                    // the boot log's lines (null: the built-in ones); {ver} is the program version
    boolean bootBeep;                      // the theme's "ping" sound plays when the boot log ends
    boolean brandCursor;                   // a blinking block after the last brand line
    float roll;                            // 0..1 strength of a faint band that rolls down the screen now and then
    String pages = "fade";                 // page change: fade | wipe | none
    int pageMs = 0;                        // 0 = the built-in speed
    Map<String, Boolean> motion = new HashMap<>();   // splash, scroll, intro, confetti, effects, hover: false turns that one off

    // ---- effects drawn over everything
    float scanlines = 0f;                  // 0..1 darkness of every other line
    int scanlineGap = 2;
    float vignette = 0f;                   // 0..1 darkening toward the corners
    float flicker = 0f;                    // 0..1 faint brightness wobble (moves, so only when animations are allowed)
    BufferedImage overlay;                 // a picture laid over the window
    String overlayMode = "tile";           // tile | stretch
    float overlayAlpha = 1f;

    // ---- pictures and sounds
    BufferedImage background, sidebarImage;
    String backgroundMode = "cover";       // cover | tile | stretch
    float backgroundAlpha = 1f;
    Map<String, byte[]> sounds = new HashMap<>();    // ping, finish, level, prestige

    // ---- cards and their pictures
    float cardOpacity = 1f;                // panels and cards: 1 solid, lower lets the background show through
    float gameOpacity = 1f;                // the game cards in the lists
    BufferedImage cardBackground;          // drawn inside every panel, under its content
    String cardBackgroundMode = "cover";   // cover | tile | stretch
    float cardBackgroundAlpha = 1f;
    BufferedImage cardFallback;            // shown on a game card that has no picture (instead of the colour and first letter)
    BufferedImage cardFrame;               // drawn over every game card: stretched in nine parts so the corners stay sharp
    int[] cardFrameSlice = {16, 16, 16, 16};   // top, right, bottom, left (pixels of the picture that stay unstretched)
    BufferedImage startIcon;               // small picture on the Start button
    BufferedImage logo;                    // replaces the program name in the sidebar
    BufferedImage[] titleIcons = new BufferedImage[10];   // level title number (0 = first title ... 9 = last) -> its emblem
    Map<String, BufferedImage> cursors = new HashMap<>();    // pointer kind (default, hand, text, move, wait) -> its picture
    int ringThick = 0, ringSize = 0, ringSegments = 40;       // the round level bar: 0 = as built
    boolean ringGlow = false;                                // a soft glow round the filled part
    String ringStyle = "", ringFill = "", ringTrack = "";     // round | flat | segmented; colours as a key (text, accent, muted) or #rrggbb
    boolean hasRing() { return ringThick > 0 || ringSize > 0 || !ringStyle.isEmpty() || !ringFill.isEmpty() || !ringTrack.isEmpty(); }   // the theme sets its own round level bar
    String cursorTint = "";                                  // "" or a theme colour (text, accent, muted) the pointers are recoloured with
    Map<String, List<BufferedImage>> cursorFrames = new HashMap<>();   // pointer kind -> its pictures, one after another, when the pointer is animated (cursors then holds the first)
    Map<String, Integer> cursorMs = new HashMap<>();         // pointer kind -> milliseconds each picture stays (animated pointers)
    Map<String, int[]> cursorHot = new HashMap<>();          // pointer kind -> the pixel that does the pointing
    Map<String, BufferedImage> navIcons = new HashMap<>();   // menu item id -> small picture shown before its name

    // ---- layout
    String sideAt = "left";                // where the sidebar sits: left | right | top | bottom | radial (a half-circle menu)
    int sideWidth = 0;                     // pixels at normal size when it is on the left or right; 0 = as built
    String headerAt = "top";               // the bar with the title, search and buttons: top | bottom
    String statusAt = "bottom";            // the bar with the status text and totals: top | bottom
    int gap = 0;                           // space between buttons in bars; 0 = as built
    Map<String, Arrange.Place> place = new LinkedHashMap<>();       // element -> where it goes

    Map<String, Object> baseColors = new LinkedHashMap<>();      // the colours as the theme file gives them
    final List<SettingsCard> settings = new ArrayList<>();          // cards the theme adds to Settings > Appearance

    /** One choice of a "choice" option: it replaces some of the theme's colours. */
    static final class Choice { String value = "", label = ""; Integer swatch; Map<String, Object> colors = new LinkedHashMap<>(); }
    /** One setting a theme offers: a list of choices, or a colour to pick. */
    static final class Option {
        String id = "", type = "choice", label = "", def = "";
        final List<Choice> choices = new ArrayList<>();
        final List<String> sets = new ArrayList<>();                 // colour keys a picked colour goes to
        final Map<String, Double> derive = new LinkedHashMap<>();    // colour key -> how far to mix the picked colour towards the background (0 to 1)
    }
    /** A card in Settings > Appearance made by the theme. */
    static final class SettingsCard { String title = "", description = ""; final List<Option> options = new ArrayList<>(); }

    static final java.util.Set<String> COLOR_KEYS = new java.util.HashSet<>(java.util.Arrays.asList("bg", "side", "card", "text", "muted", "line", "chip", "onChip", "track", "accent", "onAccent", "good", "bad", "warn", "border", "selection", "onSelection", "field", "onField", "onTitle", "taskbar", "brandFill", "onBrand", "hover", "buttonBorder", "tick", "tooltip", "onTooltip", "desktop", "windowBorder"));

    /** Reads the theme's own settings cards (a title, a description and the choices the theme offers) from the file. */
    private void parseSettings(Object o) {
        List<Object> cards = o instanceof List ? Json.list(o) : o == null ? new ArrayList<Object>() : java.util.Collections.<Object>singletonList(o);
        for (Object co : cards) {
            Map<String, Object> cm = Json.map(co);
            SettingsCard card = new SettingsCard();
            card.title = cut(Json.str(cm.get("title"), "")); card.description = Json.str(cm.get("description"), "");
            if (card.title.isEmpty()) card.title = "Theme settings";
            for (Object oo : Json.list(cm.get("options"))) {
                Map<String, Object> om = Json.map(oo);
                Option op = new Option();
                op.id = clean(Json.str(om.get("id"), ""));
                op.type = word(om.get("type"), "choice", this, "choice", "color");
                op.label = cut(Json.str(om.get("label"), op.id));
                op.def = Json.str(om.get("default"), "");
                if (op.id.isEmpty()) { problems.add("A theme setting has no id"); continue; }
                if (op.type.equals("choice")) {
                    for (Object ch : Json.list(om.get("choices"))) {
                        Map<String, Object> chm = Json.map(ch);
                        Choice c = new Choice();
                        c.value = Json.str(chm.get("value"), ""); c.label = cut(Json.str(chm.get("label"), c.value));
                        if (c.value.isEmpty()) { problems.add("A choice of \"" + op.id + "\" has no value"); continue; }
                        for (Map.Entry<String, Object> e : Json.map(chm.get("colors")).entrySet()) {
                            if (e.getKey().startsWith("_")) continue;
                            if (!COLOR_KEYS.contains(e.getKey())) { problems.add("Unknown colour \"" + e.getKey() + "\" in choice \"" + c.value + "\""); continue; }
                            c.colors.put(e.getKey(), e.getValue());
                        }
                        c.swatch = col(chm, "swatch", this);
                        if (c.swatch == null && c.colors.containsKey("text")) c.swatch = col(c.colors, "text", this);
                        if (c.swatch == null && c.colors.containsKey("accent")) c.swatch = col(c.colors, "accent", this);
                        op.choices.add(c);
                    }
                    if (op.choices.size() < 2) { problems.add("Setting \"" + op.id + "\" needs at least two choices"); continue; }
                    if (op.def.isEmpty()) op.def = op.choices.get(0).value;
                } else {
                    for (Object k : Json.list(om.get("sets"))) {
                        if (COLOR_KEYS.contains(String.valueOf(k))) op.sets.add(String.valueOf(k)); else problems.add("Unknown colour \"" + k + "\" in setting \"" + op.id + "\"");
                    }
                    for (Map.Entry<String, Object> e : Json.map(om.get("derive")).entrySet()) {
                        if (!COLOR_KEYS.contains(e.getKey())) { problems.add("Unknown colour \"" + e.getKey() + "\" in setting \"" + op.id + "\""); continue; }
                        op.derive.put(e.getKey(), clamp(Json.dbl(e.getValue(), 0.5), 0, 1));
                    }
                    if (op.sets.isEmpty() && op.derive.isEmpty()) { problems.add("Setting \"" + op.id + "\" does not set any colour"); continue; }
                    if (!op.def.isEmpty() && !app.achievementtracker.core.ThemeMath.isHex(op.def)) { problems.add("Default of \"" + op.id + "\" is not a #rrggbb colour"); op.def = ""; }
                }
                card.options.add(op);
            }
            if (!card.options.isEmpty()) settings.add(card);
        }
    }

    /** The key under which a setting of this theme is remembered. */
    String optionKey(Option o) { return "skin_opt_" + id + "_" + o.id; }

    /** Re-reads the colours with what the person picked in this theme's settings put on top. */
    void applyOptions(app.achievementtracker.core.Store store) {
        if (settings.isEmpty()) return;
        Map<String, Object> merged = new LinkedHashMap<>(baseColors);
        for (SettingsCard card : settings) for (Option o : card.options) {
            String v = store.pref(optionKey(o), o.def);
            if (o.type.equals("choice")) {
                Choice pick = null;
                for (Choice c : o.choices) if (c.value.equals(v)) pick = c;
                if (pick == null) for (Choice c : o.choices) if (c.value.equals(o.def)) pick = c;
                if (pick != null) for (Map.Entry<String, Object> e : pick.colors.entrySet()) if (!(e.getValue() instanceof String) || app.achievementtracker.core.ThemeMath.isHex((String) e.getValue())) merged.put(e.getKey(), e.getValue());
            } else if (app.achievementtracker.core.ThemeMath.isHex(v)) {
                int val = Integer.parseInt(v.substring(1), 16);
                Integer bgNow = col(merged, "bg", new Skin());
                int bgc = bgNow == null ? 0x000000 : bgNow;
                for (String k : o.sets) merged.put(k, v);
                for (Map.Entry<String, Double> e : o.derive.entrySet()) merged.put(e.getKey(), String.format("#%06x", app.achievementtracker.core.ThemeMath.mix(val, bgc, e.getValue())));
            }
        }
        int keep = problems.size();
        parseColors(merged);
        while (problems.size() > keep) problems.remove(problems.size() - 1);
    }

    final List<String> problems = new ArrayList<>();
    final List<String> used = new ArrayList<>();      // the files the theme actually reads (for Export)
    String raw = "";
    boolean builtIn;
    Source source;

    boolean motionOn(String key) { Boolean b = motion.get(key); return b == null || b; }

    // ---- reading ---------------------------------------------------------------------------------

    /**
     * Reads a theme file. It never throws: whatever is wrong (bad JSON, a value out of range, an unknown word, a missing picture) is added to
     * {@code problems} and the setting falls back to the built-in look, so a broken theme still opens.
     * The work is split by block of the file, each read by its own method below.
     */
    static Skin parse(String json, Source src, String fallbackId) {
        Skin s = new Skin();
        s.source = src;
        s.raw = json;
        Object root;
        try { root = Json.parse(json); } catch (RuntimeException e) { s.problems.add("Not valid JSON: " + e.getMessage()); s.id = clean(fallbackId); s.name = fallbackId; return s; }
        Map<String, Object> m = Json.map(root);
        long fmt = Json.lng(m.get("format"), FORMAT);
        if (fmt > FORMAT) s.problems.add("Made for a newer version of the program (format " + fmt + "); some parts may be ignored.");
        s.name = Json.str(m.get("name"), fallbackId);
        s.id = clean(Json.str(m.get("id"), fallbackId));
        s.author = Json.str(m.get("author"), "");
        s.description = Json.str(m.get("description"), "");
        s.version = Json.str(m.get("version"), "");
        s.base = Json.str(m.get("base"), "dark");

        s.baseColors = Json.map(m.get("colors"));
        s.parseColors(s.baseColors);
        s.parseSettings(m.get("settings"));

        readShape(s, m);
        readFont(s, m);
        readMotion(s, m);
        readEffects(s, m);
        readLayout(s, m);

        readAssets(s, m, src);
        readRing(s, m);
        readAssetExtras(s, m, src);
        return s;
    }

    /** The look of the window: corner radius, frames, buttons, menu, title bars and the other "shape" choices. */
    private static void readShape(Skin s, Map<String, Object> m) {
        Map<String, Object> sh = Json.map(m.get("shape"));
        s.radius = (float) clamp(Json.dbl(sh.get("radius"), 1), 0, 3);
        s.frame = word(sh.get("frame"), "round", s, "round", "line", "double", "bevel", "win95", "none");
        s.cardFrameStyle = Json.str(Json.map(m.get("cards")).get("frame"), "");
        if (!s.cardFrameStyle.isEmpty()) s.cardFrameStyle = word(s.cardFrameStyle, "", s, "round", "line", "double", "bevel", "win95", "sunken", "none");
        s.borderWidth = (float) clamp(Json.dbl(sh.get("borderWidth"), 1), 0, 6);
        Map<String, Object> shadow = Json.map(sh.get("shadow"));
        s.shadowDx = (int) clamp(Json.lng(shadow.get("x"), 0), 0, 24);
        s.shadowDy = (int) clamp(Json.lng(shadow.get("y"), 0), 0, 24);
        s.shadowColor = col(shadow, "color", s);
        s.buttons = word(sh.get("buttons"), "flat", s, "flat", "bevel", "win95", "gradient", "shadow", "outline", "text");
        s.buttonFormat = Json.str(sh.get("buttonFormat"), "%s");
        if (!s.buttonFormat.contains("%s") || s.buttonFormat.length() > 24) s.buttonFormat = "%s";
        s.nav = word(sh.get("nav"), "pill", s, "pill", "bar", "invert", "marker", "select");
        s.navDividers = Json.bool(sh.get("navDividers"), false);
        s.navInStart = Json.bool(sh.get("navInStart"), false);
        s.bars = word(sh.get("bars"), "round", s, "round", "square", "blocks");
        s.titlebar = word(sh.get("titlebar"), "plain", s, "plain", "bar", "double", "gradient");
        s.header = word(sh.get("header"), "plain", s, "plain", "titlebar");
        s.titleGradient = colList(sh.get("titleGradient"), 2, 8, s, "titleGradient");
        s.titleDirection = word(sh.get("titleDirection"), "horizontal", s, "horizontal", "vertical");
        s.fields = word(sh.get("fields"), "line", s, "line", "sunken");
        s.scrollbars = word(sh.get("scrollbars"), "thin", s, "thin", "classic");
        s.sideGradient = colList(sh.get("sideGradient"), 2, 8, s, "sideGradient");
        s.sideFrame = word(sh.get("sideFrame"), "none", s, "none", "sunken", "raised");
        s.statusStyle = word(sh.get("statusStyle"), "plain", s, "plain", "taskbar");
        s.taskbarGradient = colList(sh.get("taskbarGradient"), 2, 8, s, "taskbarGradient");
        s.brandStyle = word(sh.get("brandStyle"), "text", s, "text", "button");
        s.frameless = Json.bool(sh.get("frameless"), false);
        s.window = word(sh.get("window"), "none", s, "none", "raised", "line");
        s.windowBorderWidth = (int) clamp(Json.lng(sh.get("windowBorderWidth"), 3), 1, 8);
        s.closeLabel = cut(Json.str(sh.get("closeLabel"), ""));
        s.brandCursor = Json.bool(sh.get("brandCursor"), false);
        List<Object> br = Json.list(sh.get("brand"));
        if (br.size() >= 1) s.brand = new String[]{cut(Json.str(br.get(0), "")), br.size() >= 2 ? cut(Json.str(br.get(1), "")) : ""};
    }

    /** The font block: family list, size, case, tracking and the text cursor. */
    private static void readFont(Skin s, Map<String, Object> m) {
        Map<String, Object> f = Json.map(m.get("font"));
        Object fam = f.get("family");
        if (fam instanceof List) for (Object o : (List<?>) fam) { if (o != null) s.fonts.add(o.toString()); }
        else if (fam != null) s.fonts.add(fam.toString());
        s.fontFile = Json.str(f.get("file"), "");
        s.fontScale = (float) clamp(Json.dbl(f.get("scale"), 1), 0.6, 1.8);
        s.textCase = word(f.get("case"), "none", s, "none", "upper", "lower");
        s.tracking = (float) clamp(Json.dbl(f.get("tracking"), 0), -0.1, 0.5);
        s.crisp = Json.bool(f.get("crisp"), false);
        s.bold = Json.bool(f.get("bold"), true);
        s.caret = word(f.get("caret"), "line", s, "line", "block", "underscore");
        s.caretBlink = (int) clamp(Json.lng(f.get("caretBlink"), 530), 0, 3000);
    }

    /** The motion block: page changes, start-up animation, boot text and which animations stay on. */
    private static void readMotion(Skin s, Map<String, Object> m) {
        Map<String, Object> mo = Json.map(m.get("motion"));
        s.pages = word(mo.get("pages"), "fade", s, "fade", "wipe", "rotate", "none");
        s.startup = word(mo.get("startup"), "", s, "", "boot", "summit", "cards", "title", "glitch");
        List<Object> bl = Json.list(mo.get("bootLines"));
        if (!bl.isEmpty()) { s.bootLines = new String[Math.min(14, bl.size())]; for (int i = 0; i < s.bootLines.length; i++) { String bt = Json.str(bl.get(i), ""); s.bootLines[i] = bt.length() > 70 ? bt.substring(0, 70) : bt; } }
        s.bootBeep = Json.bool(mo.get("bootBeep"), false);
        s.pageMs = (int) clamp(Json.lng(mo.get("pageMs"), 0), 0, 2000);
        for (String k : new String[]{"splash", "scroll", "intro", "confetti", "effects", "hover"}) if (mo.containsKey(k)) s.motion.put(k, Json.bool(mo.get(k), true));
    }

    /** Screen effects (scanlines, vignette, flicker, roll) and card opacity. */
    private static void readEffects(Skin s, Map<String, Object> m) {
        Map<String, Object> fx = Json.map(m.get("effects"));
        s.scanlines = (float) clamp(Json.dbl(fx.get("scanlines"), 0), 0, 1);
        s.scanlineGap = (int) clamp(Json.lng(fx.get("scanlineGap"), 2), 2, 8);
        s.vignette = (float) clamp(Json.dbl(fx.get("vignette"), 0), 0, 1);
        s.flicker = (float) clamp(Json.dbl(fx.get("flicker"), 0), 0, 0.2);
        s.roll = (float) clamp(Json.dbl(fx.get("roll"), 0), 0, 1);

        Map<String, Object> cd = Json.map(m.get("cards"));
        s.cardOpacity = (float) clamp(Json.dbl(cd.get("opacity"), 1), 0, 1);
        s.gameOpacity = (float) clamp(Json.dbl(cd.get("gameOpacity"), 1), 0, 1);
    }

    /** Where the menu, header and status bar sit, the gap, and the per-part placement overrides (checked against the known parts and places). */
    private static void readLayout(Skin s, Map<String, Object> m) {
        Map<String, Object> lay = Json.map(m.get("layout"));
        s.sideAt = word(lay.get("sidebar"), "left", s, "left", "right", "top", "bottom", "radial");
        s.sideWidth = (int) Math.max(0, Math.min(420, Json.lng(lay.get("sidebarWidth"), 0)));
        if (s.sideWidth != 0 && s.sideWidth < 120) s.sideWidth = 120;
        s.headerAt = word(lay.get("header"), "top", s, "top", "bottom");
        s.statusAt = word(lay.get("statusBar"), "bottom", s, "top", "bottom");
        s.gap = (int) Math.max(0, Math.min(40, Json.lng(lay.get("gap"), 0)));
        for (Map.Entry<String, Object> e : Json.map(lay.get("place")).entrySet()) {
            String el = e.getKey();
            if (el.startsWith("_")) continue;
            if (!Arrange.isElement(el)) { s.problems.add("Unknown part \"" + el + "\" in layout.place (use one of " + String.join(", ", Arrange.ELEMENTS) + ")"); continue; }
            String region; int order = Integer.MIN_VALUE;
            if (e.getValue() instanceof Map) { Map<String, Object> pm = Json.map(e.getValue()); region = Json.str(pm.get("in"), null); if (pm.containsKey("order")) order = (int) Math.max(-1000, Math.min(1000, Json.lng(pm.get("order"), 0))); }
            else region = Json.str(e.getValue(), null);
            if (region != null && !Arrange.isRegion(region)) { s.problems.add("Unknown place \"" + region + "\" for " + el + " (use one of " + String.join(", ", Arrange.REGIONS) + ")"); region = null; }
            if (region != null && region.equals("hidden") && Arrange.required(el)) { s.problems.add("\"" + el + "\" cannot be hidden (it is needed to use the program)"); region = null; }
            if (region != null || order != Integer.MIN_VALUE) s.place.put(el, new Arrange.Place(region, order));
        }
    }

    /** The pictures of the theme (background, overlay, card art, icons, pointers); every file is read through the theme's own source. */
    private static void readAssets(Skin s, Map<String, Object> m, Source src) {
        Map<String, Object> as = Json.map(m.get("assets"));
        s.background = image(as.get("background"), src, s);
        s.backgroundMode = word(as.get("backgroundMode"), "cover", s, "cover", "tile", "stretch");
        s.backgroundAlpha = (float) clamp(Json.dbl(as.get("backgroundAlpha"), 1), 0, 1);
        s.sidebarImage = image(as.get("sidebar"), src, s);
        s.overlay = image(as.get("overlay"), src, s);
        s.overlayMode = word(as.get("overlayMode"), "tile", s, "tile", "stretch");
        s.overlayAlpha = (float) clamp(Json.dbl(as.get("overlayAlpha"), 1), 0, 1);
        s.cardBackground = image(as.get("cardBackground"), src, s);
        s.cardBackgroundMode = word(as.get("cardBackgroundMode"), "cover", s, "cover", "tile", "stretch");
        s.cardBackgroundAlpha = (float) clamp(Json.dbl(as.get("cardBackgroundAlpha"), 1), 0, 1);
        s.cardFallback = image(as.get("cardFallback"), src, s);
        s.cardFrame = image(as.get("cardFrame"), src, s);
        Object sl = as.get("cardFrameSlice");
        if (sl instanceof List && ((List<?>) sl).size() == 4) { int[] v = new int[4]; for (int i = 0; i < 4; i++) v[i] = (int) clamp(Json.lng(((List<?>) sl).get(i), 16), 0, 200); s.cardFrameSlice = v; }
        else if (sl != null) { int v = (int) clamp(Json.lng(sl, 16), 0, 200); s.cardFrameSlice = new int[]{v, v, v, v}; }
        if (s.cardFrame != null && (s.cardFrameSlice[1] + s.cardFrameSlice[3] >= s.cardFrame.getWidth() || s.cardFrameSlice[0] + s.cardFrameSlice[2] >= s.cardFrame.getHeight())) { s.problems.add("cardFrameSlice is as big as the picture itself; use smaller edges"); s.cardFrame = null; }
        s.logo = image(as.get("logo"), src, s);
        s.startIcon = image(as.get("startIcon"), src, s);
        for (Map.Entry<String, Object> e : Json.map(as.get("navIcons")).entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            if (!Arrange.isNavId(e.getKey())) { s.problems.add("Unknown menu item \"" + e.getKey() + "\" in navIcons (use one of " + String.join(", ", Arrange.NAV_IDS) + ")"); continue; }
            BufferedImage im = image(e.getValue(), src, s);
            if (im != null) s.navIcons.put(e.getKey(), im);
        }
        for (Map.Entry<String, Object> e : Json.map(as.get("titleIcons")).entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            int n = -1;
            try { n = Integer.parseInt(e.getKey().trim()); } catch (NumberFormatException x) { }
            if (n < 0 || n > 9) { s.problems.add("Unknown title \"" + e.getKey() + "\" in titleIcons (use 0 to 9, from the first level title to the last)"); continue; }
            s.titleIcons[n] = image(e.getValue(), src, s);
        }
        for (Map.Entry<String, Object> e : Json.map(as.get("cursors")).entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            if (cursorKind(e.getKey()) < 0) { s.problems.add("Unknown pointer \"" + e.getKey() + "\" in cursors (use default, hand, text, move, wait, resizeH, resizeV, resizeDiagDown or resizeDiagUp)"); continue; }
            List<BufferedImage> fr = new ArrayList<>();
            int gifMs = 0;
            Object cv = e.getValue();
            if (cv instanceof List) { for (Object one : (List<?>) cv) { BufferedImage f1 = image(one, src, s); if (f1 != null) fr.add(f1); } }
            else if (cv != null && cv.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".gif")) gifMs = gifFrames(cv.toString(), src, s, fr);
            else { BufferedImage f1 = image(cv, src, s); if (f1 != null) fr.add(f1); }
            if (fr.isEmpty()) continue;
            if (fr.size() > 60) { s.problems.add("Pointer \"" + e.getKey() + "\" has more than 60 pictures; only the first 60 are used"); fr = new ArrayList<>(fr.subList(0, 60)); }
            boolean big = false;
            for (BufferedImage f1 : fr) if (f1.getWidth() > 128 || f1.getHeight() > 128) big = true;
            if (big) { s.problems.add("Pointer picture \"" + e.getKey() + "\" is bigger than 128 pixels"); continue; }
            s.cursors.put(e.getKey(), fr.get(0));
            if (fr.size() > 1) { s.cursorFrames.put(e.getKey(), fr); if (gifMs > 0) s.cursorMs.put(e.getKey(), gifMs); }
        }
        Object fm = as.get("cursorFrameMs");                      // a number for every animated pointer, or {"wait": 80, ...} per kind
        if (fm instanceof Map) { for (Map.Entry<String, Object> e : Json.map(fm).entrySet()) if (cursorKind(e.getKey()) >= 0) s.cursorMs.put(e.getKey(), (int) Math.max(30, Math.min(2000, Json.lng(e.getValue(), 120)))); }
        else if (fm != null) { int ms = (int) Math.max(30, Math.min(2000, Json.lng(fm, 120))); for (String k : s.cursorFrames.keySet()) s.cursorMs.put(k, ms); }
    }

    /** The level ring: size, style, glow and the fill and track colours. */
    private static void readRing(Skin s, Map<String, Object> m) {
        Map<String, Object> rg = Json.map(m.get("ring"));
        s.ringThick = (int) Math.max(0, Math.min(26, Json.lng(rg.get("thickness"), 0)));
        s.ringSize = (int) Math.max(0, Math.min(220, Json.lng(rg.get("size"), 0)));
        s.ringSegments = (int) Math.max(8, Math.min(120, Json.lng(rg.get("segments"), 40)));
        s.ringStyle = word(rg.get("style"), "", s, "", "round", "flat", "segmented", "square", "double", "ticks", "gauge", "pixel", "chip");
        s.ringGlow = Json.bool(rg.get("glow"), false);
        for (String k : new String[]{"fill", "track"}) {
            String v = Json.str(rg.get(k), "");
            if (!v.isEmpty() && !v.equals("text") && !v.equals("accent") && !v.equals("muted") && !app.achievementtracker.core.ThemeMath.isHex(v)) { s.problems.add("ring \"" + k + "\" must be text, accent, muted or #rrggbb"); v = ""; }
            if (k.equals("fill")) s.ringFill = v; else s.ringTrack = v;
        }
    }

    /** Pointer tint, pointer hot spots and the four sound files. */
    private static void readAssetExtras(Skin s, Map<String, Object> m, Source src) {
        Map<String, Object> as = Json.map(m.get("assets"));
        String tint = Json.str(as.get("cursorTint"), "");
        if (!tint.isEmpty() && !java.util.Arrays.asList("text", "accent", "muted").contains(tint)) s.problems.add("cursorTint must be text, accent or muted");
        else s.cursorTint = tint;
        for (Map.Entry<String, Object> e : Json.map(as.get("cursorHotspots")).entrySet()) {
            if (e.getKey().startsWith("_") || !(e.getValue() instanceof List) || ((List<?>) e.getValue()).size() != 2) continue;
            List<?> l = (List<?>) e.getValue();
            s.cursorHot.put(e.getKey(), new int[]{(int) Json.lng(l.get(0), 0), (int) Json.lng(l.get(1), 0)});
        }
        Map<String, Object> snd = Json.map(as.get("sounds"));
        for (String k : new String[]{"ping", "finish", "level", "prestige"}) {
            String p = Json.str(snd.get(k), "");
            if (!p.isEmpty()) { byte[] b = read(src, p, s); if (b != null) s.sounds.put(k, b); }
        }
    }

    static final String[] CURSOR_KINDS = {"default", "hand", "text", "move", "wait", "resizeH", "resizeV", "resizeDiagDown", "resizeDiagUp"};
    static int cursorKind(String name) { for (int i = 0; i < CURSOR_KINDS.length; i++) if (CURSOR_KINDS[i].equals(name)) return i; return -1; }

    // ---- small helpers ---------------------------------------------------------------------------

    /** A list of #rrggbb colours (between min and max of them) or null. */
    private static int[] colList(Object o, int min, int max, Skin s, String key) {
        if (!(o instanceof List)) { if (o != null) s.problems.add("\"" + key + "\" must be a list of colours"); return null; }
        List<?> l = (List<?>) o;
        if (l.size() < min || l.size() > max) { s.problems.add("\"" + key + "\" needs " + (min == max ? String.valueOf(min) : min + " to " + max) + " colours"); return null; }
        int[] out = new int[l.size()];
        for (int i = 0; i < out.length; i++) {
            String h = String.valueOf(l.get(i)).trim();
            if (h.matches("#[0-9a-fA-F]{3}")) h = "#" + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2) + h.charAt(3) + h.charAt(3);
            if (!h.matches("#[0-9a-fA-F]{6}")) { s.problems.add("\"" + key + "\" has a bad colour: " + h); return null; }
            out[i] = Integer.parseInt(h.substring(1), 16);
        }
        return out;
    }

    private static String cut(String x) { return x.length() > 20 ? x.substring(0, 20) : x; }

    static String clean(String id) {
        String x = id == null ? "" : id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-").replaceAll("^-+|-+$", "");
        return x.isEmpty() ? "theme" : (x.length() > 40 ? x.substring(0, 40) : x);
    }

    private static double clamp(double v, double lo, double hi) { return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v)); }

    /** Reads the colours section (also used again when a theme setting changes the colours). */
    private void parseColors(Map<String, Object> c) {
        Skin s = this;
        s.bg = col(c, "bg", s); s.side = col(c, "side", s); s.card = col(c, "card", s); s.text = col(c, "text", s); s.muted = col(c, "muted", s);
        s.line = col(c, "line", s); s.chip = col(c, "chip", s); s.onChip = col(c, "onChip", s); s.track = col(c, "track", s);
        s.accent = col(c, "accent", s); s.onAccent = col(c, "onAccent", s); s.good = col(c, "good", s); s.bad = col(c, "bad", s); s.warn = col(c, "warn", s);
        s.border = col(c, "border", s); s.sel = col(c, "selection", s); s.onSel = col(c, "onSelection", s);
        s.field = col(c, "field", s); s.onField = col(c, "onField", s); s.onTitle = col(c, "onTitle", s); s.taskbar = col(c, "taskbar", s);
        s.brandFill = col(c, "brandFill", s); s.onBrand = col(c, "onBrand", s); s.hover = col(c, "hover", s); s.buttonBorder = col(c, "buttonBorder", s);
        s.tick = col(c, "tick", s); s.tooltip = col(c, "tooltip", s); s.onTooltip = col(c, "onTooltip", s); s.desktop = col(c, "desktop", s); s.windowBorder = col(c, "windowBorder", s);
        s.bevel = colList(c.get("bevel"), 4, 4, s, "bevel");
        s.accentLocked = Json.bool(c.get("accentLocked"), false);
        Map<String, Object> st = Json.map(c.get("status"));
        for (String w : new String[]{"BACKLOG", "ACTIVE", "IDLE", "COMPLETED"}) { Integer v = col(st, w, s); if (v != null) s.status.put(w, String.format("#%06x", v)); }

    }

    private static Integer col(Map<String, Object> m, String key, Skin s) {
        Object o = m.get(key);
        if (o == null) return null;
        String h = o.toString().trim();
        if (h.matches("#[0-9a-fA-F]{3}")) h = "#" + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2) + h.charAt(3) + h.charAt(3);
        if (!h.matches("#[0-9a-fA-F]{6}")) { s.problems.add("Colour \"" + key + "\" is not a #rrggbb colour: " + h); return null; }
        return Integer.parseInt(h.substring(1), 16);
    }

    private static String word(Object o, String def, Skin s, String... allowed) {
        if (o == null) return def;
        String v = o.toString().toLowerCase(Locale.ROOT);
        for (String a : allowed) if (a.equals(v)) return v;
        s.problems.add("Unknown value \"" + o + "\" (use one of " + String.join(", ", allowed) + ")");
        return def;
    }

    static byte[] read(Source src, String path, Skin s) {
        if (src == null || path == null || path.isEmpty()) return null;
        String p = path.replace('\\', '/');
        if (p.startsWith("/") || p.contains("..") || p.contains(":")) { s.problems.add("File path not allowed: " + path); return null; }
        byte[] b = src.read(p);
        if (b == null) { s.problems.add("Missing file: " + path); return null; }
        if (!s.used.contains(p)) s.used.add(p);
        if (b.length > MAX_ASSET) { s.problems.add("File too big (4 MB at most): " + path); return null; }
        return b;
    }

    /** Reads the pictures of an animated GIF into `out` (each already combined with the ones before it) and returns the delay of the first one in milliseconds, or 0. */
    private static int gifFrames(String path, Source src, Skin s, List<BufferedImage> out) {
        byte[] b = read(src, path, s);
        if (b == null) return 0;
        try (javax.imageio.stream.ImageInputStream in = javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(b))) {
            java.util.Iterator<javax.imageio.ImageReader> it = javax.imageio.ImageIO.getImageReadersByFormatName("gif");
            if (!it.hasNext()) { s.problems.add("Cannot read GIF: " + path); return 0; }
            javax.imageio.ImageReader r = it.next();
            r.setInput(in);
            int n = Math.min(60, r.getNumImages(true)), delay = 0, w = 0, h = 0;
            BufferedImage canvas = null;
            for (int i = 0; i < n; i++) {
                BufferedImage f = r.read(i);
                int x = 0, y = 0;
                String disposal = "none";
                try {
                    org.w3c.dom.Node root = r.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                    for (org.w3c.dom.Node c = root.getFirstChild(); c != null; c = c.getNextSibling()) {
                        org.w3c.dom.NamedNodeMap a = c.getAttributes();
                        if (c.getNodeName().equals("ImageDescriptor") && a != null) { x = Integer.parseInt(a.getNamedItem("imageLeftPosition").getNodeValue()); y = Integer.parseInt(a.getNamedItem("imageTopPosition").getNodeValue()); }
                        if (c.getNodeName().equals("GraphicControlExtension") && a != null) {
                            disposal = a.getNamedItem("disposalMethod").getNodeValue();
                            if (i == 0) delay = Integer.parseInt(a.getNamedItem("delayTime").getNodeValue()) * 10;
                        }
                    }
                } catch (Exception e) { /* a GIF without the extras: full-size pictures */ }
                if (canvas == null) { w = Math.max(f.getWidth() + x, 1); h = Math.max(f.getHeight() + y, 1); canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }
                java.awt.Graphics2D g = canvas.createGraphics();
                g.drawImage(f, x, y, null);
                g.dispose();
                BufferedImage copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D gc = copy.createGraphics();
                gc.drawImage(canvas, 0, 0, null);
                gc.dispose();
                out.add(copy);
                if (disposal.equals("restoreToBackgroundColor")) { java.awt.Graphics2D gd = canvas.createGraphics(); gd.setComposite(java.awt.AlphaComposite.Clear); gd.fillRect(x, y, f.getWidth(), f.getHeight()); gd.dispose(); }
            }
            r.dispose();
            return delay;
        } catch (Exception e) { s.problems.add("Cannot read GIF " + path + ": " + e.getMessage()); return 0; }
    }

    private static BufferedImage image(Object path, Source src, Skin s) {
        if (path == null) return null;
        byte[] b = read(src, path.toString(), s);
        if (b == null) return null;
        try {
            BufferedImage img = javax.imageio.ImageIO.read(new ByteArrayInputStream(b));
            if (img == null) s.problems.add("Not a picture: " + path);
            else if ((long) img.getWidth() * img.getHeight() > 16_000_000L) { s.problems.add("Picture too large: " + path); return null; }
            return img;
        } catch (Exception e) { s.problems.add("Cannot read picture " + path + ": " + e.getMessage()); return null; }
    }

    /** The theme's own font file, registered with Java so it can be used by name, or null. */
    java.awt.Font loadFont() {
        if (fontFile.isEmpty()) return null;
        byte[] b = read(source, fontFile, this);
        if (b == null) return null;
        try {
            java.awt.Font f = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new ByteArrayInputStream(b));
            java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            return f;
        } catch (Exception e) { problems.add("Cannot use font " + fontFile + ": " + e.getMessage()); return null; }
    }

    /** What the Settings list shows under the name. */
    String summary() {
        StringBuilder sb = new StringBuilder();
        if (!author.isEmpty()) sb.append("by ").append(author);
        if (!description.isEmpty()) sb.append(sb.length() > 0 ? " - " : "").append(description);
        return sb.toString();
    }
}
