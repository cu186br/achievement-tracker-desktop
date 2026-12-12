package app.achievementtracker.desktop;
public class DevAccessTest {
    static int f;
    static void c(boolean ok, String n) { if (!ok) { f++; System.out.println("FAIL: " + n); } }
    public static void main(String[] a) {
        c(DevAccess.fromText("76561198000000000").equals("76561198000000000"), "bare");
        c(DevAccess.fromText(" https://steamcommunity.com/profiles/76561198000000000/ ").equals("76561198000000000"), "url");
        c(DevAccess.fromText("someone").isEmpty(), "vanity");
        c(DevAccess.vanityOf("https://steamcommunity.com/id/some_one/").equals("some_one"), "vanity url");
        c(DevAccess.vanityOf("some_one").equals("some_one"), "vanity plain");
        System.out.println(f == 0 ? "DevAccessTest ok" : f + " failed");
        if (f > 0) System.exit(1);
    }
}
