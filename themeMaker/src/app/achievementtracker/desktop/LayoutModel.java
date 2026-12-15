package app.achievementtracker.desktop;

import java.util.*;

/**
 * Where every part of the window sits, as the Theme Maker's layout diagram edits it. It starts from what the theme says (on top of the
 * built-in places, exactly as the program resolves them), moves parts between areas, and writes back only what differs from the built-in layout.
 */
final class LayoutModel {
    private final Map<String, Arrange.Place> now = new LinkedHashMap<>();
    private final Map<String, Arrange.Place> builtIn = Arrange.resolve(null);

    private LayoutModel() { }

    /** The layout the theme describes. */
    static LayoutModel of(ThemeModel t) {
        LayoutModel m = new LayoutModel();
        for (Map.Entry<String, Arrange.Place> e : Arrange.resolve(t.skin()).entrySet()) m.now.put(e.getKey(), new Arrange.Place(e.getValue().in, e.getValue().order));
        return m;
    }

    String regionOf(String element) { Arrange.Place p = now.get(element); return p == null ? "hidden" : p.in; }

    /** The parts in an area, in the order the program lays them out. */
    List<String> in(String region) {
        List<String> ids = new ArrayList<>();
        for (Map.Entry<String, Arrange.Place> e : now.entrySet()) if (e.getValue().in.equals(region)) ids.add(e.getKey());
        ids.sort((a, b) -> now.get(a).order != now.get(b).order ? Integer.compare(now.get(a).order, now.get(b).order) : Integer.compare(index(a), index(b)));
        return ids;
    }

    private static int index(String id) { for (int i = 0; i < Arrange.ELEMENTS.length; i++) if (Arrange.ELEMENTS[i].equals(id)) return i; return 99; }

    /** True when the part may go to that area (the menu and the More button must stay on screen). */
    boolean allowed(String element, String region) { return Arrange.isElement(element) && Arrange.isRegion(region) && !(region.equals("hidden") && Arrange.required(element)); }

    /** Puts a part in an area at a position (0 = first). Returns false, changing nothing, when that is not allowed. */
    boolean move(String element, String region, int position) {
        if (!allowed(element, region)) return false;
        List<String> list = in(region);
        int was = list.indexOf(element);
        list.remove(element);
        int at = Math.max(0, Math.min(position, list.size()));
        list.add(at, element);
        if (was == at && now.get(element).in.equals(region)) return true;
        now.get(element).in = region;
        for (int i = 0; i < list.size(); i++) now.get(list.get(i)).order = (i + 1) * 10;      // the area is numbered again, so the position sticks
        return true;
    }

    /** Back to the built-in places. */
    void reset() { for (Map.Entry<String, Arrange.Place> e : builtIn.entrySet()) { now.get(e.getKey()).in = e.getValue().in; now.get(e.getKey()).order = e.getValue().order; } }

    /** Writes layout.place into the theme: only the parts that are not where the built-in layout puts them. */
    void write(ThemeModel t) {
        for (String el : Arrange.ELEMENTS) {
            Arrange.Place d = builtIn.get(el), p = now.get(el);
            String path = "layout.place." + el;
            if (p.in.equals(d.in) && p.order == d.order) t.set(path, null);
            else if (p.order == d.order) t.set(path, p.in);
            else { Map<String, Object> m = new LinkedHashMap<>(); m.put("in", p.in); m.put("order", (long) p.order); t.set(path, m); }
        }
    }

    /** True when nothing differs from the built-in layout. */
    boolean isBuiltIn() {
        for (String el : Arrange.ELEMENTS) { Arrange.Place d = builtIn.get(el), p = now.get(el); if (!p.in.equals(d.in) || p.order != d.order) return false; }
        return true;
    }
}
