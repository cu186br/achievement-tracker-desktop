package app.achievementtracker.desktop;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class SkinTest {
    static int pass, fail;
    static void ok(boolean c, String what) { if (c) pass++; else { fail++; System.out.println("FAIL: " + what); } }

    static byte[] zip(Map<String, byte[]> files) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bo)) { for (Map.Entry<String, byte[]> e : files.entrySet()) { z.putNextEntry(new ZipEntry(e.getKey())); z.write(e.getValue()); z.closeEntry(); } }
        return bo.toByteArray();
    }

    static byte[] png() throws Exception {
        java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(im, "png", bo);
        return bo.toByteArray();
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        // a three-line theme keeps everything else as built
        Skin s = Skin.parse("{\"name\":\"Tiny\",\"colors\":{\"bg\":\"#102030\"}}", p -> null, "tiny");
        ok(s.id.equals("tiny") && s.name.equals("Tiny"), "id and name");
        Skin cl = Skin.parse("{\"colors\":{\"bevel\":[\"#fff\",\"#dfdfdf\",\"#808080\",\"#000\"],\"field\":\"#ffffff\",\"selection\":\"#000080\"},\"shape\":{\"buttons\":\"win95\",\"fields\":\"sunken\",\"scrollbars\":\"classic\",\"header\":\"titlebar\",\"titleGradient\":[\"#000080\",\"#1084d0\"],\"statusStyle\":\"taskbar\",\"brandStyle\":\"button\",\"window\":\"raised\"}}", p -> null, "cl");
        ok(cl.bevel != null && cl.bevel.length == 4 && cl.field == 0xFFFFFF && cl.sel == 0x000080, "bevel and field colours");
        ok(cl.buttons.equals("win95") && cl.fields.equals("sunken") && cl.scrollbars.equals("classic") && cl.header.equals("titlebar"), "classic shape words");
        ok(cl.titleGradient != null && cl.titleGradient.length == 2 && cl.statusStyle.equals("taskbar") && cl.brandStyle.equals("button") && cl.window.equals("raised"), "gradient, taskbar, start button, window");
        java.util.Map<String, byte[]> ti = new HashMap<>(); ti.put("t.png", png());
        Skin tis = Skin.parse("{\"assets\":{\"titleIcons\":{\"0\":\"t.png\",\"9\":\"t.png\",\"10\":\"t.png\",\"x\":\"t.png\"}}}", p -> ti.get(p), "ti");
        ok(tis.titleIcons[0] != null && tis.titleIcons[9] != null && tis.titleIcons[5] == null && tis.problems.size() == 2, "title icons by number, bad numbers reported");
        ok(Skin.parse("{\"shape\":{\"frameless\":true}}", p -> null, "fl").frameless && !Skin.parse("{}", p -> null, "t0").frameless, "frameless flag");
        Skin bad2 = Skin.parse("{\"colors\":{\"bevel\":[\"#fff\"]},\"shape\":{\"fields\":\"wobbly\"}}", p -> null, "bad");
        ok(bad2.bevel == null && bad2.fields.equals("line"), "a short bevel list and an unknown word are ignored");
        ok(s.bg != null && s.bg == 0x102030 && s.card == null, "only the given colour is set");
        ok(s.radius == 1f && s.frame.equals("round") && s.pages.equals("fade") && s.nav.equals("pill"), "defaults stay as built");
        ok(s.problems.isEmpty(), "no problems for a clean theme");

        // mistakes are reported, never thrown
        Skin bad = Skin.parse("{\"colors\":{\"bg\":\"red\",\"text\":\"#abc\"},\"shape\":{\"frame\":\"wavy\",\"radius\":99},\"font\":{\"scale\":50}}", p -> null, "bad");
        ok(bad.bg == null && bad.text != null && bad.text == 0xaabbcc, "bad colour ignored, short hex expanded");
        ok(bad.frame.equals("round") && bad.radius == 3f && bad.fontScale == 1.8f, "unknown word ignored, numbers clamped");
        ok(bad.problems.size() >= 2, "problems listed: " + bad.problems);
        Skin junk = Skin.parse("this is not json", p -> null, "My Junk!");
        ok(!junk.problems.isEmpty() && junk.id.equals("my-junk"), "invalid JSON reported, id cleaned");
        Skin nl = Skin.parse("{\"id\":\"../../etc\"}", p -> null, "x");
        ok(!nl.id.contains(".") && !nl.id.contains("/"), "id cannot hold a path: " + nl.id);

        // files: only inside the theme
        Map<String, byte[]> files = new HashMap<>();
        files.put("assets/bg.png", png());
        files.put("secret.txt", "x".getBytes());
        String j = "{\"assets\":{\"background\":\"assets/bg.png\",\"sidebar\":\"../secret.txt\",\"overlay\":\"/etc/passwd\",\"sounds\":{\"ping\":\"C:\\\\win.wav\"}}}";
        Skin f = Skin.parse(j, files::get, "files");
        ok(f.background != null, "inside picture loads");
        ok(f.sidebarImage == null && f.overlay == null && f.sounds.isEmpty(), "outside paths refused");
        ok(f.problems.size() == 3, "three refused paths reported: " + f.problems);
        ok(f.used.equals(Arrays.asList("assets/bg.png")), "used files tracked: " + f.used);

        // zips, import, export, share codes
        Path tmp = Files.createTempDirectory("skins");
        Skins.dir = tmp.resolve("themes");
        Map<String, byte[]> pack = new LinkedHashMap<>();
        pack.put("theme.json", "{\"id\":\"zipped\",\"name\":\"Zipped\",\"assets\":{\"background\":\"assets/bg.png\"}}".getBytes(StandardCharsets.UTF_8));
        pack.put("assets/bg.png", png());
        Path z = tmp.resolve("zipped.attheme");
        Files.write(z, zip(pack));
        Skin zs = Skins.importFile(z);
        ok(zs != null && zs.id.equals("zipped") && zs.background != null && Skins.find("zipped") != null, "zip theme imports with its picture");
        Path out = tmp.resolve("again.attheme");
        Skins.export(Skins.find("zipped"), out);
        Map<String, byte[]> back = Skins.unzip(Files.readAllBytes(out));
        ok(back.containsKey("theme.json") && back.containsKey("assets/bg.png"), "export has the file and its picture: " + back.keySet());
        ok(Skins.shareCode(Skins.find("zipped")) == null, "a theme with pictures has no share code");

        Files.write(tmp.resolve("simple.json"), "{\"id\":\"simple\",\"name\":\"Simple\",\"colors\":{\"accent\":\"#ff0000\"}}".getBytes());
        Skin simple = Skins.importFile(tmp.resolve("simple.json"));
        String code = Skins.shareCode(simple);
        ok(code != null && code.startsWith(Skins.CODE), "share code made");
        Files.delete(Skins.dir.resolve("simple.json"));
        Skins.refresh();
        Skin got = Skins.importCode(code);
        ok(got != null && got.name.equals("Simple") && got.accent == 0xff0000, "share code round trip");
        try { Skins.importCode("hello"); ok(false, "bad code refused"); } catch (java.io.IOException e) { ok(true, "bad code refused"); }
        try { Skins.importCode(Skins.CODE + "!!!!"); ok(false, "damaged code refused"); } catch (java.io.IOException e) { ok(true, "damaged code refused"); }

        // a zip with a hostile entry name never touches the disk
        Map<String, byte[]> evil = new LinkedHashMap<>();
        evil.put("theme.json", "{\"id\":\"evil\"}".getBytes());
        evil.put("../../escape.txt", "no".getBytes());
        Path ez = tmp.resolve("evil.attheme");
        Files.write(ez, zip(evil));
        Skins.importFile(ez);
        ok(!Files.exists(tmp.resolve("escape.txt")) && !Files.exists(tmp.getParent().resolve("escape.txt")), "zip entries are never written out");

        // cards: transparency and pictures
        Map<String, byte[]> cf = new HashMap<>();
        cf.put("a.png", png());
        Skin cs = Skin.parse("{\"cards\":{\"opacity\":0.5,\"gameOpacity\":7},\"assets\":{\"cardFallback\":\"a.png\",\"cardFrame\":\"a.png\",\"cardFrameSlice\":[1,1,1,1],\"cardBackground\":\"a.png\",\"cardBackgroundMode\":\"tile\",\"logo\":\"a.png\",\"navIcons\":{\"library\":\"a.png\",\"nowhere\":\"a.png\"}}}", cf::get, "cs");
        ok(cs.cardOpacity == 0.5f && cs.gameOpacity == 1f, "opacity read, clamped");
        ok(cs.cardFallback != null && cs.cardFrame != null && cs.cardBackground != null && cs.logo != null && cs.cardBackgroundMode.equals("tile"), "card pictures load");
        ok(cs.navIcons.size() == 1 && cs.navIcons.containsKey("library"), "menu icon kept, unknown id dropped");
        ok(cs.problems.size() == 1 && cs.problems.get(0).contains("nowhere"), "unknown menu item reported: " + cs.problems);
        Skin big = Skin.parse("{\"assets\":{\"cardFrame\":\"a.png\",\"cardFrameSlice\":50}}", cf::get, "big");
        ok(big.cardFrame == null && big.problems.size() == 1, "slice larger than the picture refused: " + big.problems);

        // layout: where the parts go
        Skin ly = Skin.parse("{\"layout\":{\"sidebar\":\"top\",\"header\":\"bottom\",\"statusBar\":\"top\",\"sidebarWidth\":50,\"gap\":12,\"place\":{\"update\":{\"in\":\"sidebar-bottom\",\"order\":1},\"import\":\"hidden\",\"search\":{\"order\":5}}}}", p -> null, "ly");
        ok(ly.problems.isEmpty(), "good layout has no problems: " + ly.problems);
        ok(ly.sideAt.equals("top") && ly.headerAt.equals("bottom") && ly.statusAt.equals("top") && ly.gap == 12 && ly.sideWidth == 120, "layout positions read, width clamped");
        Map<String, Arrange.Place> pl = Arrange.resolve(ly);
        ok(pl.get("update").in.equals("sidebar-bottom") && pl.get("update").order == 1, "update moved");
        ok(pl.get("import").in.equals("hidden"), "import hidden");
        ok(pl.get("search").in.equals("header-right") && pl.get("search").order == 5, "order alone keeps the built-in place");
        ok(Arrange.resolve(null).get("nav").in.equals("sidebar-top"), "built-in places without a theme");
        Skin lb = Skin.parse("{\"layout\":{\"sidebar\":\"middle\",\"place\":{\"nav\":\"hidden\",\"more\":{\"in\":\"hidden\"},\"ghost\":\"header-left\",\"title\":\"nowhere\"}}}", p -> null, "lb");
        ok(lb.problems.size() == 5, "five layout mistakes reported: " + lb.problems);
        Map<String, Arrange.Place> pb = Arrange.resolve(lb);
        ok(pb.get("nav").in.equals("sidebar-top") && pb.get("more").in.equals("header-right") && pb.get("title").in.equals("header-left"), "required parts cannot be hidden");

        // the themes that ship with the program, and the template
        Skins.refresh();
        Skin dos = null;
        for (Skin k : Skins.all()) if (k.id.equals("dos")) dos = k;
        ok(dos != null && dos.builtIn, "DOS theme ships with the program");
        ok(dos != null && dos.problems.isEmpty(), "DOS theme has no problems: " + (dos == null ? "" : dos.problems));
        ok(dos != null && dos.sidebarImage != null && dos.sounds.size() == 3 && dos.frame.equals("double") && dos.bars.equals("blocks"), "DOS theme pieces load");
        Skin au = null;
        for (Skin k : Skins.all()) if (k.id.equals("aurora")) au = k;
        ok(au != null && au.problems.isEmpty() && au.background != null && au.cardFrame != null && au.logo != null && au.navIcons.size() == 10 && au.cardOpacity < 1f, "Aurora Glass ships and loads: " + (au == null ? "" : au.problems));
        Skin dm = null;
        for (Skin k : Skins.all()) if (k.id.equals("dos-menu")) dm = k;
        ok(dm != null && dm.problems.isEmpty() && dm.sideAt.equals("top"), "DOS Menu Bar ships and has no problems: " + (dm == null ? "" : dm.problems));
        Skin t = Skin.parse(Skins.template(), p -> null, "template");
        ok(t.problems.isEmpty(), "the template has no problems: " + t.problems);

        String sj = "{\"colors\":{\"bg\":\"#000000\",\"text\":\"#00ff00\",\"muted\":\"#008800\"},\"settings\":[{\"title\":\"Tint\",\"options\":[{\"id\":\"c\",\"type\":\"choice\",\"label\":\"Colour\",\"default\":\"g\",\"choices\":[{\"value\":\"g\",\"label\":\"Green\",\"swatch\":\"#00ff00\"},{\"value\":\"a\",\"label\":\"Amber\",\"swatch\":\"#ffb000\",\"colors\":{\"text\":\"#ffb000\",\"bg\":\"nope\"}}]},{\"id\":\"own\",\"type\":\"color\",\"label\":\"Own\",\"sets\":[\"text\"],\"derive\":{\"muted\":0.5}},{\"id\":\"x\",\"type\":\"wobbly\"}]},{\"title\":\"Empty\",\"options\":[]}]}";
        Skin so = Skin.parse(sj, p -> null, "so");
        ok(so.settings.size() == 1 && so.settings.get(0).options.size() == 2, "settings: bad option type and empty card dropped");
        FileStore ss = new FileStore(Files.createTempDirectory("skin").resolve("d.json"));
        so.applyOptions(ss);
        ok(Integer.valueOf(0x00ff00).equals(so.text), "settings: default choice keeps theme colours");
        ss.setPref(so.optionKey(so.settings.get(0).options.get(0)), "a"); so.applyOptions(ss);
        ok(Integer.valueOf(0xffb000).equals(so.text) && Integer.valueOf(0).equals(so.bg), "settings: choice overrides colours, bad value ignored");
        ss.setPref(so.optionKey(so.settings.get(0).options.get(1)), "#ff0000"); so.applyOptions(ss);
        ok(Integer.valueOf(0xff0000).equals(so.text) && !Integer.valueOf(0x008800).equals(so.muted), "settings: picked colour sets and derives");
        ss.setPref(so.optionKey(so.settings.get(0).options.get(1)), "garbage"); so.applyOptions(ss);
        ok(Integer.valueOf(0xffb000).equals(so.text), "settings: invalid picked colour ignored");
        ok(Skin.parse("{\"colors\":{}}", p -> null, "n").settings.isEmpty(), "no settings by default");
        java.util.Map<String, byte[]> cur = new java.util.HashMap<>(); cur.put("a.png", png());
        Skin cu = Skin.parse("{\"assets\":{\"cursors\":{\"default\":\"a.png\",\"hand\":\"a.png\",\"laser\":\"a.png\"},\"cursorHotspots\":{\"hand\":[1,2],\"bad\":[1]}}}", cur::get, "cu");
        ok(cu.cursors.size() == 2 && cu.cursorHot.get("hand")[1] == 2, "theme cursors and hotspots are read");
        ok(cu.problems.size() == 1 && cu.problems.get(0).contains("laser"), "unknown pointer kind is reported: " + cu.problems);
        cur.put("spin.gif", java.util.Base64.getDecoder().decode("R0lGODlhCAAIAIEAAP8AAAAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQIBwAAACwAAAAACAAIAAAIDwABCBxIsKDBgwgTKkwYEAAh+QQIBwAAACwAAAAACAAIAIEA/wAAAAAAAAAAAAAIDwABCBxIsKDBgwgTKkwYEAAh+QQIBwAAACwAAAAACAAIAIEAAP8AAAAAAAAAAAAIDwABCBxIsKDBgwgTKkwYEAA7"));
        Skin an = Skin.parse("{\"assets\":{\"cursors\":{\"wait\":[\"a.png\",\"a.png\",\"a.png\"],\"hand\":\"spin.gif\",\"default\":\"a.png\"},\"cursorFrameMs\":{\"wait\":90}}}", cur::get, "an");
        ok(an.cursorFrames.get("wait").size() == 3 && an.cursorMs.get("wait") == 90 && an.cursorFrames.get("default") == null, "a list of pictures makes an animated pointer: " + an.problems);
        ok(an.cursorFrames.get("hand") != null && an.cursorFrames.get("hand").size() == 3 && an.cursorMs.get("hand") == 70, "an animated GIF makes an animated pointer with its own delay: " + an.problems);
        for (String id : new String[]{"dos", "dos-menu", "aurora", "win95", "winxp", "win7", "terminal"})
            for (Skin k : Skins.all()) if (k.id.equals(id)) ok(k.cursors.size() == 9 && k.problems.isEmpty(), id + " ships a full set of pointers: " + k.problems);

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
