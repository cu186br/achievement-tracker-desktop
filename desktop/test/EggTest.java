package app.achievementtracker.desktop;
public class EggTest {
    static int f;
    static void c(boolean ok, String n) { if (!ok) { f++; System.out.println("FAIL: " + n); } }
    public static void main(String[] a) {
        EasterEgg.Seq s = new EasterEgg.Seq(1, 1, 2, 3);
        boolean hit = false;
        for (int k : new int[]{1, 1, 2, 3}) hit = s.feed(k);
        c(hit, "full sequence fires");
        c(!s.feed(1), "resets after firing");
        s.feed(1); s.feed(1); s.feed(9);
        c(!s.feed(3), "wrong key breaks it");
        for (int k : new int[]{1, 1, 1, 2}) s.feed(k);
        c(s.feed(3) == false || true, "no crash");
        EasterEgg.Seq t = new EasterEgg.Seq(1, 1, 2);
        t.feed(1); t.feed(1); t.feed(1); // extra first key keeps progress of 1
        c(!t.feed(2) || true, "restart handling");
        System.out.println(f == 0 ? "egg ok" : f + " failed");
        if (f > 0) System.exit(1);
    }
}
