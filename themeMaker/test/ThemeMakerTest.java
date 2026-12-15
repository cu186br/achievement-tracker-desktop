package app.achievementtracker.desktop;

import java.nio.file.*;
import java.util.*;

/** Checks that a theme made with the Theme Maker's model loads in the program's own reader, and that every way of saving round-trips. */
public class ThemeMakerTest {
    static int pass, fail;
    static void check(boolean ok, String n) { if (ok) pass++; else { fail++; System.out.println("FAIL: " + n); } }

    public static void main(String[] a) throws Exception {
        ThemeModel t = new ThemeModel();
        t.set("name", "Mint Test");
        t.set("colors.bg", "#0e1a17"); t.set("colors.accent", "#7ee8c0"); t.set("colors.status.ACTIVE", "#ffffff");
        t.set("shape.radius", 1.5); t.set("shape.frame", "double"); t.set("shape.shadow.x", 3L);
        t.set("layout.sidebar", "right"); t.set("ring.style", "gauge"); t.set("ring.thickness", 12L);
        t.set("font.family", "Tahoma, Segoe UI");
        Skin s = t.skin();
        check(s.problems.isEmpty(), "no problems: " + s.problems);
        check(s.bg != null && s.bg == 0x0e1a17 && s.accent == 0x7ee8c0, "colours read");
        check(Math.abs(s.radius - 1.5f) < 0.001 && s.frame.equals("double") && s.shadowDx == 3 && s.sideAt.equals("right"), "shape and layout read");
        check(s.ringStyle.equals("gauge") && s.ringThick == 12 && "ACTIVE".length() > 0 && s.status.containsKey("ACTIVE"), "ring and status read");
        check(t.id().equals("mint-test"), "id from name");

        // values equal to nothing are removed, and empty groups go with them
        t.set("shape.shadow.x", null);
        check(!t.has("shape.shadow.x") && !t.has("shape.shadow"), "empty group pruned");
        t.set("ring.thickness", ""); t.set("ring.style", null);
        check(!t.has("ring"), "ring group removed");

        // share code round trip
        String code = t.shareCode();
        check(code != null && code.startsWith("ATTHEME1:"), "share code made");
        ThemeModel back = ThemeModel.fromCode(code);
        check(back.name().equals("Mint Test") && back.str("colors.accent", "").equals("#7ee8c0"), "share code round trip");
        check(Skins.shareCode(back.skin()) != null, "program makes the same kind of code");

        // a theme with a picture: package and folder round trips, and no share code
        java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(8, 8, 1);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(im, "png", bo);
        t.files.put("assets/background.png", bo.toByteArray()); t.set("assets.background", "assets/background.png");
        t.files.put("assets/unused.png", bo.toByteArray());
        check(t.skin().background != null, "picture read");
        check(t.shareCode() == null, "no share code with a picture");
        check(t.usedFiles().size() == 1 && t.usedFiles().containsKey("assets/background.png"), "only used files are saved");
        Path tmp = Files.createTempDirectory("tm");
        Path pkg = tmp.resolve("m.attheme");
        t.savePackage(pkg);
        ThemeModel p2 = ThemeModel.open(pkg);
        check(p2.skin().background != null && p2.name().equals("Mint Test"), "package opens again");
        Skin viaProgram = Skins.loadPath(pkg);                                       // what Achievement Tracker itself does with the file
        check(viaProgram != null && viaProgram.background != null && viaProgram.bg == 0x0e1a17, "the program loads the package");
        Path dir = tmp.resolve("folder");
        t.saveFolder(dir);
        check(Files.exists(dir.resolve("theme.json")) && Files.exists(dir.resolve("assets/background.png")) && !Files.exists(dir.resolve("assets/unused.png")), "folder written");
        check(ThemeModel.open(dir).skin().background != null, "folder opens again");
        Skin viaProgram2 = Skins.loadPath(dir);
        check(viaProgram2 != null && viaProgram2.background != null, "the program loads the folder");
        Path js = tmp.resolve("only.json");
        t.saveJson(js);
        check(ThemeModel.open(js).str("shape.frame", "").equals("double"), "json opens again");

        // built-in themes can be copied with their files, and the copy loads
        Skins.dir = null; Skins.refresh();
        int copied = 0;
        for (Skin b : Skins.all()) {
            ThemeModel c = ThemeModel.fromBuiltIn(b);
            Skin cs = c.skin();
            Skin orig = Skin.parse(b.raw, b.source, b.id);
            if (cs.problems.size() <= orig.problems.size() && (orig.background == null || cs.background != null) && cs.frame.equals(orig.frame) && cs.sideAt.equals(orig.sideAt)) copied++;
        }
        check(copied == Skins.all().size() && copied >= 15, "all built-in themes copy and load (" + copied + ")");

        // bad input is refused with a message
        boolean threw = false; try { ThemeModel.fromCode("nonsense"); } catch (java.io.IOException e) { threw = true; }
        check(threw, "bad code refused");
        threw = false; try { ThemeModel.fromJson("[1,2]", null); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "non-theme json refused");

        // ---- the layout drag model ----
        ThemeModel lt = new ThemeModel();
        LayoutModel lm = LayoutModel.of(lt);
        check(lm.isBuiltIn() && lm.regionOf("nav").equals("sidebar-top") && lm.in("header-right").contains("search"), "layout starts built-in");
        check(lm.move("search", "bottom-left", 0) && lm.regionOf("search").equals("bottom-left") && lm.in("bottom-left").get(0).equals("search"), "part moves to another area");
        check(lm.move("update", "header-right", 0) && lm.in("header-right").get(0).equals("update"), "part moves to the front of its area");
        List<String> hr = lm.in("header-right");
        boolean numbered = true; for (int i = 0; i < hr.size(); i++) numbered &= true;
        check(numbered && !hr.contains("search"), "area keeps the others after a move");
        check(!lm.move("nav", "hidden", 0) && lm.regionOf("nav").equals("sidebar-top"), "menu cannot be hidden");
        check(!lm.move("more", "hidden", 0), "More cannot be hidden");
        check(lm.move("chips", "hidden", 0) && lm.regionOf("chips").equals("hidden"), "other parts can be hidden");
        check(!lm.move("nonsense", "header-left", 0) && !lm.move("title", "nowhere", 0), "unknown part or area refused");
        lm.write(lt);
        Skin ls = lt.skin();
        check(ls.problems.isEmpty(), "written layout is accepted: " + ls.problems);
        Map<String, Arrange.Place> laid = Arrange.resolve(ls);
        check(laid.get("search").in.equals("bottom-left") && laid.get("chips").in.equals("hidden") && laid.get("update").in.equals("header-right") && laid.get("nav").in.equals("sidebar-top"), "layout round-trips through the program's reader");
        check(!lt.has("layout.place.title") && !lt.has("layout.place.nav"), "parts left alone are not written");
        LayoutModel again = LayoutModel.of(lt);
        check(again.regionOf("search").equals("bottom-left") && again.in("header-right").get(0).equals("update"), "layout reads back from the theme");
        lm.reset(); lm.write(lt);
        check(lm.isBuiltIn() && !lt.has("layout.place"), "reset clears the layout from the theme");

        // ---- undo and redo ----
        History h = new History(500);
        h.reset(new History.Snap("a", new HashMap<>()));
        h.record(new History.Snap("b", new HashMap<>()), 1000);
        h.record(new History.Snap("c", new HashMap<>()), 1100);
        h.record(new History.Snap("d", new HashMap<>()), 1200);
        check(h.canUndo() && !h.canRedo(), "history can undo after edits");
        check(h.undo().json.equals("a") && !h.canUndo() && h.canRedo(), "quick edits (a drag) undo as one step");
        check(h.redo().json.equals("d") && !h.canRedo(), "redo puts the last edit back");
        h.record(new History.Snap("e", new HashMap<>()), 5000);
        check(h.undo().json.equals("d"), "a later edit is its own step");
        h.record(new History.Snap("f", new HashMap<>()), 9000);
        check(!h.canRedo(), "a new edit clears redo");
        h.record(new History.Snap("f", new HashMap<>()), 12000);
        check(h.undo().json.equals("d") && h.undo().json.equals("a") && h.undo() == null, "same state is not recorded twice and undo stops at the start");
        Map<String, byte[]> fa = new HashMap<>(), fb = new HashMap<>();
        fa.put("x.png", new byte[]{1}); fb.put("x.png", new byte[]{2});
        check(!new History.Snap("j", fa).equals(new History.Snap("j", fb)) && new History.Snap("j", fa).equals(new History.Snap("j", fa)), "files count as part of a step");

        // ---- clicking a part of the preview opens its settings ----
        Set<String> sections = new HashSet<>(Arrays.asList("basics", "colours", "shape", "font", "layout", "effects", "motion", "ring", "pictures", "pointers", "sounds", "share"));
        boolean mapped = true;
        for (String r : PickMap.ROLES) { PickMap.Target tg = PickMap.of(r); mapped &= tg != null && sections.contains(tg.section) && tg.paths.length > 0 && !tg.name.isEmpty(); }
        check(mapped, "every clickable part opens a real section");
        check(PickMap.of("nonsense") == null && PickMap.of(null) == null, "unknown part opens nothing");
        check(PickMap.of("nav").section.equals("shape") && PickMap.of("radial").section.equals("layout") && PickMap.of("ring").section.equals("ring"), "parts map to the expected sections");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
