package app.achievementtracker.desktop;

import java.util.*;

/**
 * Undo and redo for the theme being made. After every edit the Theme Maker hands over the theme as it now is; edits that follow one another
 * closely (dragging a slider, typing) count as one step, so one Undo takes back the whole drag.
 */
final class History {
    /** The theme at one moment: its theme.json text and the files it holds. */
    static final class Snap {
        final String json;
        final Map<String, byte[]> files;
        Snap(String json, Map<String, byte[]> files) { this.json = json; this.files = new LinkedHashMap<>(files); }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Snap)) return false;
            Snap s = (Snap) o;
            if (!json.equals(s.json) || files.size() != s.files.size()) return false;
            for (Map.Entry<String, byte[]> e : files.entrySet()) if (!Arrays.equals(e.getValue(), s.files.get(e.getKey()))) return false;
            return true;
        }
        @Override public int hashCode() { return json.hashCode(); }
    }

    private final Deque<Snap> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private Snap now;
    private long lastAt;
    private final long quiet;
    private static final int MAX = 200;

    History(long quietMillis) { quiet = quietMillis; }

    /** Starts again from this theme (a new, opened or pasted theme): nothing to undo yet. */
    void reset(Snap s) { undo.clear(); redo.clear(); now = s; lastAt = 0; }

    /** An edit happened and the theme is now `s`. Edits within the quiet time of the last one join its step. */
    void record(Snap s, long atMillis) {
        if (now == null) { now = s; return; }
        if (s.equals(now)) return;
        if (undo.isEmpty() || atMillis - lastAt > quiet) { undo.push(now); while (undo.size() > MAX) undo.removeLast(); }
        now = s;
        lastAt = atMillis;
        redo.clear();
    }

    boolean canUndo() { return !undo.isEmpty(); }
    boolean canRedo() { return !redo.isEmpty(); }
    Snap current() { return now; }

    /** The theme to go back to, or null. */
    Snap undo() {
        if (undo.isEmpty()) return null;
        redo.push(now);
        now = undo.pop();
        lastAt = 0;
        return now;
    }

    Snap redo() {
        if (redo.isEmpty()) return null;
        undo.push(now);
        now = redo.pop();
        lastAt = 0;
        return now;
    }
}
