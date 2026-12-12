package app.achievementtracker.desktop;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** A theme's own mouse pointers. The program's windows ask for the usual arrow, hand, text and move pointers; while a theme with cursors is active they are swapped for the theme's pictures. */
final class Cursors {
    private Cursors() {}

    static final String[] KINDS = Skin.CURSOR_KINDS;
    private static final int[] TYPES = {Cursor.DEFAULT_CURSOR, Cursor.HAND_CURSOR, Cursor.TEXT_CURSOR, Cursor.MOVE_CURSOR, Cursor.WAIT_CURSOR, Cursor.E_RESIZE_CURSOR, Cursor.N_RESIZE_CURSOR, Cursor.NW_RESIZE_CURSOR, Cursor.NE_RESIZE_CURSOR};

    /** The pointer kind a standard pointer type belongs to: the two ends of a resize share one picture. */
    private static int indexOf(int type) {
        switch (type) {
            case Cursor.W_RESIZE_CURSOR: return 5;
            case Cursor.S_RESIZE_CURSOR: return 6;
            case Cursor.SE_RESIZE_CURSOR: return 7;
            case Cursor.SW_RESIZE_CURSOR: return 8;
            default: for (int i = 0; i < TYPES.length; i++) if (TYPES[i] == type) return i; return -1;
        }
    }
    private static final Map<Cursor, Boolean> OURS = new WeakHashMap<>();
    private static final Map<String, Cursor> CACHE = new HashMap<>();
    private static Skin cachedFor;
    private static boolean installed;
    private static Component animHolder;          // where an animated pointer is showing now
    private static int animType;

    private static boolean animated(int kindIndex) { Skin k = Look.skin; java.util.List<BufferedImage> f = k == null ? null : k.cursorFrames.get(KINDS[kindIndex]); return f != null && f.size() > 1; }

    static int kind(String name) { return Skin.cursorKind(name); }

    /** The theme's pointer for a standard pointer type (Cursor.HAND_CURSOR and so on), or null when the theme has none. */
    static Cursor custom(Skin s, int type) {
        if (s == null || s.cursors.isEmpty() || !Look.cursorsOn || GraphicsEnvironment.isHeadless()) return null;
        if (cachedFor != s) { CACHE.clear(); cachedFor = s; }
        for (int i = indexOf(type); i >= 0; i = -1) {
            String k = KINDS[i];
            BufferedImage im = s.cursors.get(k);
            if (im == null) return null;                // a pointer the theme leaves out stays the system one
            java.util.List<BufferedImage> fr = s.cursorFrames.get(k);
            int frame = 0;
            if (fr != null && fr.size() > 1) {            // an animated pointer: the picture that belongs to this moment
                Integer ms = s.cursorMs.get(k);
                frame = (int) ((System.currentTimeMillis() / Math.max(30, ms == null ? 120 : ms)) % fr.size());
                im = fr.get(frame);
            }
            int tint = tintColour(s);
            String ck = k + ":" + tint + ":" + frame;
            Cursor c = CACHE.get(ck);
            if (c == null) {
                if (tint >= 0) im = tinted(im, tint);
                try {
                    Toolkit tk = Toolkit.getDefaultToolkit();
                    Dimension best = tk.getBestCursorSize(im.getWidth(), im.getHeight());
                    int bw = best.width > 0 ? best.width : im.getWidth(), bh = best.height > 0 ? best.height : im.getHeight();
                    BufferedImage canvas = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = canvas.createGraphics();
                    g.drawImage(im, 0, 0, null);
                    g.dispose();
                    int[] hot = s.cursorHot.get(k);
                    Point hp = new Point(hot == null ? 0 : Math.max(0, Math.min(bw - 1, hot[0])), hot == null ? 0 : Math.max(0, Math.min(bh - 1, hot[1])));
                    c = tk.createCustomCursor(canvas, hp, "theme-" + k + (fr != null && fr.size() > 1 ? "#" + frame : ""));
                } catch (Exception | Error e) { return null; }
                CACHE.put(ck, c);
                OURS.put(c, Boolean.TRUE);
            }
            return c;
        }
        return null;
    }

    /** The colour the pointers are recoloured with: the theme's, which follows the person's choice in the theme's own settings. -1 when the pictures are used as they are. */
    private static int tintColour(Skin s) {
        switch (s.cursorTint) {
            case "text": return Look.text;
            case "accent": return Look.acc;
            case "muted": return Look.muted;
            default: return -1;
        }
    }

    /** Light parts of the picture become the colour, dark parts (the outline) a deep shade of it; see-through stays see-through. */
    static BufferedImage tinted(BufferedImage im, int rgb) {
        BufferedImage out = new BufferedImage(im.getWidth(), im.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int fr = rgb >> 16 & 255, fg = rgb >> 8 & 255, fb = rgb & 255;
        for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) {
            int p = im.getRGB(x, y), a = p >>> 24;
            if (a == 0) continue;
            double l = ((p >> 16 & 255) * 0.299 + (p >> 8 & 255) * 0.587 + (p & 255) * 0.114) / 255.0;
            double k = 0.12 + 0.88 * l;
            out.setRGB(x, y, a << 24 | (int) (fr * k) << 16 | (int) (fg * k) << 8 | (int) (fb * k));
        }
        return out;
    }

    /**
     * Sets a component's pointer only when it is different from the one it already has. Code that runs on every mouse move must use this: on Windows,
     * every setCursor call makes the system look the pointer up again, and doing that many times a second (above all straight after the window was
     * switched back to) makes the pointer flick between the arrow and the hand.
     */
    static void set(Component c, Cursor cur) {
        // A system pointer is swapped for the theme's own picture here, the same way the mouse listener below would do it a moment later. Without this,
        // code that asks for the plain hand on every mouse move and the listener that replaces it would undo each other again and again: that is a flicker.
        if (cur != null && !OURS.containsKey(cur) && cur.getType() != Cursor.CUSTOM_CURSOR) { Cursor t = custom(Look.skin, cur.getType()); if (t != null) cur = t; }
        if (c.isCursorSet() && c.getCursor() == cur) return;
        if (!c.isCursorSet() && cur == null) return;
        c.setCursor(cur);
    }

    /** The pointer to use for a standard type: the theme's picture when it has one, else the system pointer. For code that sets a pointer on every mouse move. */
    static Cursor of(int type) {
        Cursor c = custom(Look.skin, type);
        return c != null ? c : Cursor.getPredefinedCursor(type);
    }

    /** The nearest component at or above c that has a pointer of its own set (the window when none does). */
    private static Component holder(Component c) {
        Component h = c;
        while (h != null && !h.isCursorSet()) h = h.getParent();
        if (h != null) return h;
        Window w = javax.swing.SwingUtilities.getWindowAncestor(c);
        return w != null ? w : c;
    }

    /**
     * Gives the window the same pointer as the component under the mouse. Windows keeps a pointer for the window as well as the one the program picks
     * for each component, and answers every mouse move with the window's own. When the two differ (the window says arrow, the button says hand) the
     * pointer flicks between them for as long as the mouse is over the button. Keeping them equal removes the disagreement; a component without a
     * pointer of its own gets the theme's arrow.
     */
    private static void keepWindowInStep(Component c) {
        if (custom(Look.skin, Cursor.DEFAULT_CURSOR) == null) return;            // only needed when a theme draws its own pointers
        Window w = javax.swing.SwingUtilities.getWindowAncestor(c);
        if (w == null) return;
        Cursor want = null;
        for (Component x = c; x != null && !(x instanceof Window); x = x.getParent()) if (x.isCursorSet()) { want = x.getCursor(); break; }
        if (want == null) want = custom(Look.skin, Cursor.DEFAULT_CURSOR);
        if (want != null && (!w.isCursorSet() || w.getCursor() != want)) w.setCursor(want);
    }

    /** Starts swapping pointers in every window as the mouse moves over it. */
    static void install() {
        if (installed || GraphicsEnvironment.isHeadless()) return;
        installed = true;
        Toolkit.getDefaultToolkit().addAWTEventListener(ev -> {
            Component c = ((java.awt.event.MouseEvent) ev).getComponent();
            if (c == null) return;
            Cursor cur = c.getCursor();
            if (cur == null) return;
            Component holder = holder(c);                    // the component the pointer really belongs to: children without their own pointer share their parent's
            if (OURS.containsKey(cur)) {                       // one of ours: put the system one back if the theme no longer has it, or a new colour
                String n = cur.getName();
                if (n.indexOf('#') > 0) n = n.substring(0, n.indexOf('#'));
                int i = n.startsWith("theme-") ? kind(n.substring(6)) : -1;
                Cursor now = i >= 0 ? custom(Look.skin, TYPES[i]) : null;
                if (i >= 0 && now != cur) holder.setCursor(now != null ? now : i == 0 ? null : Cursor.getPredefinedCursor(TYPES[i]));
                if (i >= 0 && animated(i)) { animHolder = holder; animType = TYPES[i]; }
                return;
            }
            Cursor sw = custom(Look.skin, cur.getType());
            if (sw != null) { holder.setCursor(sw); int i = indexOf(cur.getType()); if (i >= 0 && animated(i)) { animHolder = holder; animType = TYPES[i]; } }
        }, AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
        // The same pointer is also kept on the window itself (see keepWindowInStep), after the swapping above has run.
        Toolkit.getDefaultToolkit().addAWTEventListener(ev -> {
            Component c = ((java.awt.event.MouseEvent) ev).getComponent();
            if (c != null && !(c instanceof Window)) keepWindowInStep(c);
        }, AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
        // an animated pointer changes picture on its own, even while the mouse is held still
        new javax.swing.Timer(40, e -> {
            Component h = animHolder;
            if (h == null || !h.isShowing()) return;
            Cursor now = custom(Look.skin, animType), cur = h.getCursor();
            if (now == null || now == cur || cur == null || !OURS.containsKey(cur)) return;
            h.setCursor(now);
            Window w = javax.swing.SwingUtilities.getWindowAncestor(h);          // the window's own copy moves on too
            if (w != null && w.isCursorSet() && w.getCursor() == cur) w.setCursor(now);
        }).start();
    }
}
