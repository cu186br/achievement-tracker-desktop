import app.achievementtracker.core.Models.*;
import app.achievementtracker.desktop.FileStore;

import java.nio.file.*;
import java.util.*;

public class FileStoreTest {
    static int pass, fail;
    static void check(boolean ok, String n) { if (ok) pass++; else { fail++; System.out.println("FAIL: " + n); } }

    public static void main(String[] a) throws Exception {
        Path f = Files.createTempDirectory("atd").resolve("data.json");
        FileStore s = new FileStore(f);
        Game g = new Game(10); g.name = "Alpha \"A\""; g.hours = 5.5; g.collected = 3; g.total = 10; g.status = "ACTIVE"; g.lastUnlock = 99; s.saveGame(g);
        RetroGame r = new RetroGame(7); r.title = "Sonic"; r.total = 20; r.collected = 4; r.pts = 33; r.checkedCollected = 4; s.saveRetro(r);
        s.saveMissing(10, Arrays.asList(new Missing("Win", "Do it", 12.5)));
        s.saveMissing(-7, Arrays.asList(new Missing("Ring", "Get rings", 40, 10)));
        s.saveBuy(new BuyItem(5, "Hades", 1));
        s.setPref("key", "abc"); s.setPref("note:10", "hello");
        s.flush();
        FileStore t = new FileStore(f);
        Game h = t.game(10);
        check(h != null && h.name.equals("Alpha \"A\"") && h.hours == 5.5 && h.status.equals("ACTIVE") && h.lastUnlock == 99, "game round trip");
        check(t.retroGame(7).pts == 33 && t.retroGame(7).checkedCollected == 4 && t.retroGame(7).ptsTotal == -1, "retro round trip");
        check(t.missing(10).size() == 1 && t.missing(10).get(0).pct == 12.5 && t.missing(-7).get(0).points == 10, "missing round trip");
        check(t.buy().size() == 1 && t.buy().get(0).name.equals("Hades"), "buy round trip");
        check(t.pref("key", "").equals("abc") && t.pref("note:10", "").equals("hello") && t.pref("nope", "x").equals("x"), "prefs round trip");
        t.saveGame(new Game(11)); t.flush();
        check(new FileStore(f).games().size() == 2, "second save adds");
        // backup and restore
        Path b1 = t.backup(3);
        check(Files.exists(b1) && t.backups().size() == 1, "backup written");
        t.saveGame(new Game(12)); t.setPref("key", "changed"); t.flush();
        t.restore(b1);
        check(t.games().size() == 2 && t.game(12) == null && t.pref("key", "").equals("abc") && t.buy().size() == 1, "restore brings the old data back");
        check(new FileStore(f).games().size() == 2, "restore is saved to the file");
        check(t.backups().size() == 2, "restore backs up current data first");
        Path bad = f.resolveSibling("bad.json"); Files.write(bad, "not json {{".getBytes());
        boolean threw = false; try { t.restore(bad); } catch (Exception e) { threw = true; }
        check(threw && t.games().size() == 2, "bad backup changes nothing");
        // power-cut recovery: empty file -> newest backup
        Path d2 = Files.createTempDirectory("atr"); Path f2 = d2.resolve("data.json");
        FileStore r1 = new FileStore(f2); r1.saveGame(new Game(1)); r1.saveGame(new Game(2)); r1.flush(); r1.backup(3);
        Files.write(f2, new byte[0]);
        FileStore r2 = new FileStore(f2);
        check(r2.games().size() == 2 && !r2.recoveryNote.isEmpty(), "empty file recovers from backup");
        check(Files.list(d2).anyMatch(x -> x.getFileName().toString().startsWith("data.corrupt-")), "bad file kept aside");
        // half-written file, complete .tmp
        Path d3 = Files.createTempDirectory("atr"); Path f3 = d3.resolve("data.json");
        FileStore q1 = new FileStore(f3); q1.saveGame(new Game(5)); q1.flush();
        Files.copy(f3, d3.resolve("data.json.tmp")); Files.write(f3, "{\"games\":[{\"a\":".getBytes());
        check(new FileStore(f3).game(5) != null, "truncated file recovers from .tmp");
        // missing data file but leftover .tmp
        Path d4 = Files.createTempDirectory("atr"); Path f4 = d4.resolve("data.json");
        FileStore p1 = new FileStore(f4); p1.saveGame(new Game(8)); p1.flush(); Files.move(f4, d4.resolve("data.json.tmp"));
        check(new FileStore(f4).game(8) != null, "missing file recovers from .tmp");
        // nothing usable: starts empty, does not throw
        Path d5 = Files.createTempDirectory("atr"); Path f5 = d5.resolve("data.json"); Files.write(f5, "garbage".getBytes());
        FileStore z = new FileStore(f5);
        check(z.games().isEmpty() && !z.recoveryNote.isEmpty(), "unreadable and no backup starts empty");
        // a big file
        FileStore big = new FileStore(Files.createTempDirectory("atd").resolve("big.json"));
        for (int i = 0; i < 100000; i++) { Game x = new Game(i + 1); x.name = "Game " + i; x.hours = i % 50; big.saveGame(x); }
        long t0 = System.currentTimeMillis(); big.flush();
        System.out.println("100,000 games written in " + (System.currentTimeMillis() - t0) + " ms");
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
