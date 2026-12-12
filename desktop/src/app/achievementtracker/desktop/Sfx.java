package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;

/**
 * Short sounds made on the spot (no sound files): glassy bells, soft pads, a low thump, sparkles and a little room echo.
 * Muted from Settings; silent when the computer has no sound output.
 *   ping      a new unlock          finish    a game completed
 *   level     a level up            prestige:N  the prestige moment for tier N (about nine seconds, timed to the animation)
 */
final class Sfx {
    private Sfx() { }

    private static final float RATE = 44100f;
    private static Clip longClip;

    static boolean on(Store s) { return !"0".equals(s.pref("sound_on", "1")); }

    /** Loudness from 0 to 1 (Settings > Sound volume); applied to every sound made from now on. */
    private static volatile double volume = 1.0;

    static void setVolume(Store s) {
        try { volume = Math.max(0, Math.min(100, Integer.parseInt(s.pref("sound_volume", "100").trim()))) / 100.0; }
        catch (NumberFormatException e) { volume = 1.0; }
    }

    static void play(Store s, String kind) {
        if (!on(s)) return;
        setVolume(s);
        playNow(kind);
    }

    /** Plays a sound whatever the sound setting says (for the developer tests). */
    static void playNow(String kind) {
        final byte[] own = Look.skin == null ? null : Look.skin.sounds.get(kind.startsWith("prestige") ? "prestige" : kind);
        Thread t = new Thread(() -> {
            if (own != null) {                                    // the theme brings its own sound
                try {
                    Clip c = AudioSystem.getClip();
                    c.open(AudioSystem.getAudioInputStream(new java.io.ByteArrayInputStream(own)));
                    try { javax.sound.sampled.FloatControl fc = (javax.sound.sampled.FloatControl) c.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN); fc.setValue((float) Math.max(fc.getMinimum(), Math.min(0, 20 * Math.log10(Math.max(0.0001, volume * volume))))); } catch (RuntimeException e) { /* no volume control */ }
                    c.addLineListener(ev -> { if (ev.getType() == javax.sound.sampled.LineEvent.Type.STOP) c.close(); });
                    c.start();
                    return;
                } catch (Throwable e) { /* a sound that cannot play: use the built-in one */ }
            }
            try {
                short[] pcm = render(kind);
                final double gain = volume * volume;        // a squared curve feels even to the ear
                if (gain < 0.999) { pcm = pcm.clone(); for (int i = 0; i < pcm.length; i++) pcm[i] = (short) Math.round(pcm[i] * gain); }
                byte[] buf = new byte[pcm.length * 2];
                for (int i = 0; i < pcm.length; i++) { buf[i * 2] = (byte) (pcm[i] & 0xff); buf[i * 2 + 1] = (byte) ((pcm[i] >> 8) & 0xff); }
                Clip c = AudioSystem.getClip();
                c.open(new AudioFormat(RATE, 16, 2, true, false), buf, 0, buf.length);
                c.addLineListener(ev -> { if (ev.getType() == javax.sound.sampled.LineEvent.Type.STOP) c.close(); });
                if (kind.startsWith("prestige")) synchronized (Sfx.class) { stop(); longClip = c; }
                c.start();
            } catch (Throwable e) { /* no sound device: stay quiet */ }
        }, "sfx");
        t.setDaemon(true);
        t.start();
    }

    /** Cuts the long prestige sound short (when the animation is skipped). */
    static synchronized void stop() {
        try { if (longClip != null) { longClip.stop(); longClip.close(); } } catch (Throwable e) { /* ignore */ }
        longClip = null;
    }

    // ---- the sounds ---------------------------------------------------------------------------------

    private static String cachedKind;
    private static short[] cachedPcm;

    /** Renders a long sound ahead of time (on another thread), so it starts the instant it is wanted. `then` runs on the screen thread when ready. */
    static void prewarm(String kind, Runnable then) {
        Thread t = new Thread(() -> {
            try { render(kind); } catch (Throwable e) { /* played later without the head start */ }
            if (then != null) javax.swing.SwingUtilities.invokeLater(then);
        }, "sfx-prewarm");
        t.setDaemon(true);
        t.start();
    }

    /** Stereo, interleaved 16-bit. The last prestige sound is kept, since it takes a moment to make. */
    static synchronized short[] render(String kind) {
        if (kind.startsWith("prestige")) {
            if (!kind.equals(cachedKind) || cachedPcm == null) { cachedPcm = build(kind); cachedKind = kind; }
            return cachedPcm;
        }
        return build(kind);
    }

    private static short[] build(String kind) {
        Mix m;
        if (kind.startsWith("prestige")) {
            int tier = 1;
            try { tier = Math.max(1, Math.min(6, Integer.parseInt(kind.substring(kind.indexOf(':') + 1)))); } catch (RuntimeException e) { /* tier 1 */ }
            m = prestige(tier);
        } else if (kind.equals("level")) m = level();
        else if (kind.equals("finish")) m = finish();
        else m = ping();
        return m.finish();
    }

    private static Mix ping() {
        Mix m = new Mix(2.4, 0.22, 0.18);
        m.bell(0.00, 1318.5, 0.55, 0.50, -0.25);        // E6
        m.bell(0.075, 1975.5, 0.45, 0.42, 0.25);        // B6
        m.sparkle(0.10, 4, 0.18, 0.10, 3);
        return m;
    }

    private static Mix finish() {
        Mix m = new Mix(3.4, 0.30, 0.22);
        double[] arp = {523.25, 659.25, 783.99, 1046.5};   // C E G C, climbing
        for (int i = 0; i < arp.length; i++) m.bell(i * 0.085, arp[i], 0.55, 0.9, -0.5 + i * 0.33);
        double[] chord = {523.25, 659.25, 783.99, 1046.5, 1318.5};
        for (int i = 0; i < chord.length; i++) m.bell(0.40 + i * 0.012, chord[i], 0.42, 1.5, -0.6 + i * 0.3);
        m.pad(0.40, 261.63, 1.4, 0.18, 0.02, 0.7, 0);
        m.pad(0.40, 392.0, 1.4, 0.12, 0.02, 0.7, 0);
        m.sparkle(0.50, 14, 1.3, 0.16, 11);
        return m;
    }

    private static Mix level() {
        Mix m = new Mix(4.0, 0.34, 0.24);
        m.boom(0.0, 0.55);
        double[] run = {392.0, 493.88, 587.33, 783.99, 987.77, 1174.7};   // a G major run
        for (int i = 0; i < run.length; i++) m.bell(0.06 + i * 0.07, run[i], 0.45, 0.8, -0.7 + i * 0.28);
        double t = 0.55;
        m.pad(t, 196.0, 1.8, 0.20, 0.03, 1.0, 0);          // G
        m.pad(t, 392.0, 1.8, 0.16, 0.03, 1.0, 0);
        m.pad(t, 587.33, 1.8, 0.13, 0.03, 1.0, -0.2);      // D
        m.pad(t, 987.77, 1.8, 0.10, 0.03, 1.0, 0.2);       // B
        m.bell(t, 1567.98, 0.50, 1.8, 0.1);                // G6
        m.bell(t + 0.05, 1174.7, 0.35, 1.6, -0.3);
        m.sparkle(t + 0.05, 20, 1.8, 0.16, 5);
        return m;
    }

    /** About nine seconds, laid on the animation: a swell while the window fades, a rising build, then the burst at 3.1 s. */
    private static Mix prestige(int tier) {
        double root = 110.0 * Math.pow(2, (tier - 1) * 2 / 12.0);      // each tier is a whole tone higher
        Mix m = new Mix(10.0, 0.40, 0.34);
        double burst = 3.1;
        // the fade: a low drone swells in
        m.pad(0.0, root, burst + 0.25, 0.30, 1.0, 0.25, 0);
        m.pad(0.0, root * 1.5, burst + 0.25, 0.18, 1.2, 0.25, 0);
        // the ring charges: a rising sweep and a heartbeat that speeds up
        m.riser(1.1, burst - 1.1, root * 4, root * 40, 0.22);
        m.whoosh(1.3, burst - 1.3, 0.20);
        double[] beats = {1.4, 1.95, 2.4, 2.72, 2.92, 3.02};
        for (int i = 0; i < beats.length; i++) m.thump(beats[i], 0.18 + 0.05 * i, root);
        // the burst
        m.boom(burst, 0.95);
        m.whoosh(burst, 0.5, 0.35);
        double[] chord = {root * 4, root * 5, root * 6, root * 8};     // a bright major chord
        for (int i = 0; i < chord.length; i++) m.pad(burst, chord[i], 4.0, 0.20, 0.04, 2.2, -0.4 + i * 0.27);
        double[] cascade = {root * 12, root * 15, root * 18, root * 24};
        for (int i = 0; i < cascade.length; i++) m.bell(burst + 0.04 + i * 0.09, cascade[i], 0.55, 3.0, -0.7 + i * 0.45);
        m.bell(burst + 0.20, root * 32, 0.40, 3.5, 0);
        // the trophy settles: sparkles thinning out
        m.sparkle(burst + 0.15, 46, 4.8, 0.17, 29);
        return m;
    }

    // ---- a tiny synthesizer -------------------------------------------------------------------------

    private static final class Mix {
        final float[] l, r;
        final double wet, size;
        final Random rnd = new Random(42);

        Mix(double seconds, double wet, double size) {
            int n = (int) (seconds * RATE);
            l = new float[n]; r = new float[n];
            this.wet = wet; this.size = size;
        }

        private void put(int i, double v, double pan) {
            if (i < 0 || i >= l.length) return;
            double a = (pan + 1) * Math.PI / 4;
            l[i] += (float) (v * Math.cos(a));
            r[i] += (float) (v * Math.sin(a));
        }

        /** A glassy chime: a few partials, each fading at its own speed. */
        void bell(double t0, double f, double amp, double decay, double pan) {
            double[] ratio = {1, 2.0, 3.0, 4.2, 5.4}, a = {1, .50, .26, .13, .07}, d = {1, .7, .45, .3, .2};
            int start = (int) (t0 * RATE), n = (int) (Math.min(decay * 4.5, 6.0) * RATE);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE, att = Math.min(1, t / 0.002), v = 0;
                for (int k = 0; k < ratio.length; k++) {
                    double fk = f * ratio[k];
                    if (fk > 15000) continue;
                    v += a[k] * Math.sin(2 * Math.PI * fk * t) * Math.exp(-t / (decay * d[k] * 0.45));
                }
                put(start + i, v * att * amp * 0.5, pan);
            }
        }

        /** A soft sustained tone: stacked harmonics with a slow swell, held at a perfectly steady pitch. */
        void pad(double t0, double f, double dur, double amp, double attack, double release, double pan) {
            int start = (int) (t0 * RATE), n = (int) ((dur + release) * RATE);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double env = Math.min(1, t / Math.max(attack, 0.001)) * (t < dur ? 1 : Math.max(0, 1 - (t - dur) / release));
                double v = 0;
                for (int h = 1; h <= 6; h++) {
                    double w = 1.0 / (h * h * 0.6 + 0.4);
                    v += w * 2 * Math.sin(2 * Math.PI * f * h * t);
                }
                put(start + i, v * env * amp * 0.25, pan);
            }
        }

        /** A deep hit: a sine that drops in pitch, with a short click on the front. */
        void boom(double t0, double amp) {
            int start = (int) (t0 * RATE), n = (int) (1.6 * RATE);
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                ph += 2 * Math.PI * (38 + 95 * Math.exp(-t * 7)) / RATE;
                double v = Math.sin(ph) * Math.exp(-t * 2.3) + (t < 0.012 ? (rnd.nextDouble() * 2 - 1) * (1 - t / 0.012) * 0.6 : 0);
                put(start + i, v * amp * 0.8, 0);
            }
        }

        void thump(double t0, double amp, double root) {
            int start = (int) (t0 * RATE), n = (int) (0.35 * RATE);
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                ph += 2 * Math.PI * (root * 0.5 + 40 * Math.exp(-t * 18)) / RATE;
                put(start + i, Math.sin(ph) * Math.exp(-t * 11) * amp, 0);
            }
        }

        /** A tone that glides upward and gets louder. */
        void riser(double t0, double dur, double f0, double f1, double amp) {
            int start = (int) (t0 * RATE), n = (int) (dur * RATE);
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double u = i / (double) n, f = f0 * Math.pow(f1 / f0, u * u);
                ph += 2 * Math.PI * f / RATE;
                double env = Math.pow(u, 2.2) * (u > 0.97 ? (1 - u) / 0.03 : 1);
                put(start + i, (Math.sin(ph) + 0.35 * Math.sin(ph * 2.0)) * env * amp * 0.5, Math.sin(u * 6) * 0.5);
            }
        }

        /** Air: noise that opens up and brightens. */
        void whoosh(double t0, double dur, double amp) {
            int start = (int) (t0 * RATE), n = (int) (dur * RATE);
            double yl = 0, yr = 0;
            for (int i = 0; i < n; i++) {
                double u = i / (double) n, a = 0.02 + 0.5 * u * u;
                yl += a * ((rnd.nextDouble() * 2 - 1) - yl);
                yr += a * ((rnd.nextDouble() * 2 - 1) - yr);
                double env = Math.pow(u, 1.6) * (u > 0.9 ? (1 - u) / 0.1 : 1) * amp;
                if (start + i >= 0 && start + i < l.length) { l[start + i] += (float) (yl * env); r[start + i] += (float) (yr * env); }
            }
        }

        /** Little high chimes scattered over a span, fading out as it goes. */
        void sparkle(double t0, int count, double span, double amp, long seed) {
            Random q = new Random(seed);
            for (int i = 0; i < count; i++) {
                double u = q.nextDouble(), t = t0 + Math.pow(u, 1.3) * span;
                double[] scale = {1318.5, 1568.0, 1760.0, 2093.0, 2349.3, 2637.0, 3136.0, 3520.0};
                double f = scale[q.nextInt(scale.length)] * (q.nextBoolean() ? 1 : 1.5 > 1 ? 1 : 1);
                bell(t, f, amp * (1 - u * 0.75) * (0.5 + 0.5 * q.nextDouble()), 0.22, q.nextDouble() * 1.6 - 0.8);
            }
        }

        /** Adds the room echo, evens the level and returns 16-bit stereo. */
        short[] finish() {
            int n = l.length;
            float[] wl = new float[n], wr = new float[n];
            int[] dl = {1557, 1617, 1491, 1422, 1277, 1356}, dr = {1580, 1640, 1514, 1445, 1300, 1379};
            for (int k = 0; k < dl.length; k++) {
                comb(l, wl, (int) (dl[k] * (0.6 + size * 2.2)), 0.66f + (float) size * 0.2f);
                comb(r, wr, (int) (dr[k] * (0.6 + size * 2.2)), 0.66f + (float) size * 0.2f);
            }
            // a soft slap echo that bounces between the two sides
            int slap = (int) (0.17 * RATE);
            for (int i = slap; i < n; i++) { wl[i] += r[i - slap] * 0.18f; wr[i] += l[i - slap] * 0.18f; }
            float peak = 1e-6f;
            for (int i = 0; i < n; i++) {
                l[i] += wl[i] * (float) wet / 3f; r[i] += wr[i] * (float) wet / 3f;
                peak = Math.max(peak, Math.max(Math.abs(l[i]), Math.abs(r[i])));
            }
            float g = 0.5f / peak;                         // peak at half scale: pleasant, never clipping
            int tail = (int) (Math.min(0.6, n / RATE * 0.2) * RATE);   // a smooth fade over the last stretch, so nothing is cut off
            short[] out = new short[n * 2];
            for (int i = 0; i < n; i++) {
                float fade = i > n - tail ? (float) Math.pow((n - i) / (float) tail, 2) : 1f;
                out[i * 2] = (short) Math.max(-32767, Math.min(32767, Math.round(l[i] * g * fade * 32767)));
                out[i * 2 + 1] = (short) Math.max(-32767, Math.min(32767, Math.round(r[i] * g * fade * 32767)));
            }
            return out;
        }

        private static void comb(float[] in, float[] out, int delay, float fb) {
            float[] buf = new float[delay];
            int p = 0;
            float lp = 0;
            for (int i = 0; i < in.length; i++) {
                float y = buf[p];
                lp += 0.30f * (y - lp);                  // each trip around the loop loses some highs, so the tail dies away smoothly instead of ringing
                buf[p] = in[i] + lp * fb;
                p = (p + 1) % delay;
                out[i] += y;
            }
        }
    }
}
