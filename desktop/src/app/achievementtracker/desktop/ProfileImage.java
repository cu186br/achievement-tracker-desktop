package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Challenges;
import app.achievementtracker.core.Showcase;
import app.achievementtracker.core.Stats;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.Xp;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Draws your profile (level, showcase, badges) as a picture you can save and share. */
final class ProfileImage {
    private ProfileImage() { }

    static BufferedImage render(Store store, long nowMs, long tzMs) {
        int w = 1000, h = 600;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Look.aa(g);
        g.setColor(Look.c(Look.bg));
        g.fillRect(0, 0, w, h);
        g.setColor(Look.c(Look.card));
        g.fill(new Look.RR(20, 20, w - 40, h - 40, 28, 28));
        g.setColor(Look.c(Look.line));
        g.draw(new Look.RR(20.5f, 20.5f, w - 41, h - 41, 28, 28));

        Xp.Profile p = Xp.profile(store);
        ProfilePanel.LevelRing ring = new ProfilePanel.LevelRing(p, 120);
        ring.setSize(120, 120);
        g.translate(50, 50);
        ring.paint(g);
        g.translate(-50, -50);
        g.setFont(Look.f(32, true));
        g.setColor(Look.c(Look.text));
        g.drawString(Showcase.profileName(store), 196, 92);
        String sub = (p.prestige > 0 ? "\u2605 " + Xp.prestigeName(p.prestige) + " " + p.prestige + "  \u2022  " : "") + p.title + "  \u2022  Level " + p.level;
        g.setFont(Look.safe(Look.f(16, true), sub));
        g.setColor(Look.c(Look.acc));
        g.drawString((p.prestige > 0 ? "\u2605 " + Xp.prestigeName(p.prestige) + " " + p.prestige + "  \u2022  " : "") + p.title + "  \u2022  Level " + p.level, 196, 120);
        Look.Bar bar = new Look.Bar(p.frac, 12);
        bar.setSize(430, 12);
        g.translate(196, 136);
        bar.paint(g);
        g.translate(-196, -136);
        g.setFont(Look.f(13, false));
        g.setColor(Look.c(Look.muted));
        g.drawString(Look.num(p.xp) + " XP   •   " + Look.num(p.toNext()) + " to level " + (p.level + 1), 196, 172);

        Stats.Result s = Stats.compute(store, nowMs, tzMs);
        int streak = Challenges.streak(store, nowMs, tzMs);
        String[][] facts = {{Look.num(s.steamCollected + s.raCollected), "achievements"}, {Look.num(s.steamDone + s.raDone), "games finished"}, {Look.num(Math.round(s.hours)), "hours"}, {String.valueOf(streak), "day streak"}};
        for (int i = 0; i < facts.length; i++) {
            int x = 660 + (i % 2) * 150, y = 70 + (i / 2) * 66;
            g.setFont(Look.f(26, true));
            g.setColor(Look.c(Look.text));
            g.drawString(facts[i][0], x, y + 24);
            g.setFont(Look.f(12, false));
            g.setColor(Look.c(Look.muted));
            g.drawString(facts[i][1], x, y + 44);
        }

        g.setFont(Look.f(15, true));
        g.setColor(Look.c(Look.text));
        g.drawString("Showcase", 50, 230);
        List<Showcase.Item> items = Showcase.items(store, nowMs, tzMs);
        for (Showcase.Item it : items) Images.await(it.image);
        int tw = 288, th = 92;
        for (int i = 0; i < Showcase.MAX; i++) {
            int x = 50 + (i % 3) * (tw + 12), y = 246 + (i / 3) * (th + 12);
            if (i < items.size()) {
                javax.swing.JComponent t = ProfilePanel.tile(items.get(i), null);
                t.setSize(tw, th);
                g.translate(x, y);
                t.paint(g);
                g.translate(-x, -y);
            } else {
                g.setColor(Look.c(Look.line));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{4, 4}, 0));
                g.draw(new Look.RR(x + 0.5f, y + 0.5f, tw - 1, th - 1, 12, 12));
                g.setStroke(new BasicStroke(1f));
            }
        }

        g.setFont(Look.f(15, true));
        g.setColor(Look.c(Look.text));
        g.drawString("Badges", 50, 480);
        int x = 50, shown = 0, earned = 0;
        for (Badges.Badge b : Badges.all(store, nowMs, tzMs)) {
            if (!b.earned) continue;
            earned++;
            if (shown >= 12) continue;
            Look.BadgeIcon bi = new Look.BadgeIcon(b, 50);
            bi.setSize(50, 50);
            g.translate(x, 492);
            bi.paint(g);
            g.translate(-x, -492);
            x += 58;
            shown++;
        }
        if (earned == 0) { g.setFont(Look.f(12, false)); g.setColor(Look.c(Look.muted)); g.drawString("No badges earned yet", 50, 520); }
        g.setFont(Look.f(11, false));
        g.setColor(Look.c(Look.muted));
        String foot = "Achievement Tracker";
        g.drawString(foot, w - 40 - g.getFontMetrics().stringWidth(foot), h - 36);
        g.dispose();
        return img;
    }
}
