package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;

/** The little probe's voice: beeps and boops made on the spot (or your own .wav files, when you add them). */
final class Voice {
    private Voice() { }

    private static final int SR = 22050;
    private static final Random RND = new Random();
    private static volatile boolean busy;

    /** A short run of random beeps and boops. */
    static void space(Store s) { play(s, true, false); }

    /** A long, happy swooping boop. */
    static void weee(Store s) { play(s, false, false); }

    /** Developer tools: plays whatever the sound setting says. */
    static void test(Store s, boolean space) { play(s, space, true); }

    static boolean speaking() { return busy; }

    /** The folder with your own sound files: "voices" next to the program (or the folder named by -Dat.voices). */
    private static java.io.File folder() {
        String own = System.getProperty("at.voices");
        if (own != null && !own.isEmpty()) return new java.io.File(own);
        try {
            java.io.File jar = new java.io.File(Voice.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return new java.io.File(jar.isFile() ? jar.getParentFile() : jar, "voices");
        } catch (Exception e) { return new java.io.File("voices"); }
    }

    /** Your own .wav files whose name holds the word (space* for "space", babble* for the other line). Empty when there are none. */
    private static java.util.List<java.io.File> own(String word) {
        java.util.List<java.io.File> out = new java.util.ArrayList<>();
        java.io.File[] all = folder().listFiles();
        if (all != null) for (java.io.File f : all) if (f.isFile() && f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".wav") && f.getName().toLowerCase(java.util.Locale.ROOT).contains(word)) out.add(f);
        return out;
    }

    /** Plays the spoken start-up line on a background thread (once at a time); force skips the sound-on check. */
    private static void play(Store s, boolean space, boolean force) {
        if (busy || (!force && !Sfx.on(s))) return;
        double vol;
        try { vol = Math.max(0, Math.min(100, Integer.parseInt(s.pref("sound_volume", "100").trim()))) / 100.0; } catch (NumberFormatException e) { vol = 1.0; }
        final double gain = vol * vol;
        busy = true;
        Thread t = new Thread(() -> {
            try {
                Clip c = AudioSystem.getClip();
                java.util.List<java.io.File> mine = own(space ? "space" : "babble");
                if (!mine.isEmpty()) {                                    // your own recording
                    javax.sound.sampled.AudioInputStream in = AudioSystem.getAudioInputStream(mine.get(RND.nextInt(mine.size())));
                    c.open(in);
                    try {
                        javax.sound.sampled.FloatControl fc = (javax.sound.sampled.FloatControl) c.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
                        fc.setValue((float) Math.max(fc.getMinimum(), 20 * Math.log10(Math.max(gain, 0.0001))));
                    } catch (RuntimeException e) { /* no volume control: full volume */ }
                } else {
                    short[] pcm = space ? spaceLine() : weeeLine();
                    byte[] buf = new byte[pcm.length * 2];
                    for (int i = 0; i < pcm.length; i++) {
                        int v = (int) Math.round(pcm[i] * gain);
                        buf[i * 2] = (byte) (v & 0xff); buf[i * 2 + 1] = (byte) ((v >> 8) & 0xff);
                    }
                    c.open(new AudioFormat(SR, 16, 1, true, false), buf, 0, buf.length);
                }
                c.addLineListener(ev -> { if (ev.getType() == javax.sound.sampled.LineEvent.Type.STOP) { c.close(); busy = false; } });
                c.start();
            } catch (Throwable e) { busy = false; }       // no sound device: stay quiet
        }, "buddy-voice");
        t.setDaemon(true);
        t.start();
    }

    // ---- the beeps and boops ------------------------------------------------------------------------

    private static final class Tones {
        float[] out = new float[SR * 6];
        int n;
        double phase;

        /** One beep or boop gliding from f0 to f1 (Hz). `square` mixes in a little buzz for a chirpier, more robotic sound. */
        void beep(double dur, double f0, double f1, double amp, double square) {
            int len = (int) (dur * SR);
            for (int i = 0; i < len && n < out.length; i++, n++) {
                double u = (double) i / len;
                double f = f0 * Math.pow(f1 / f0, u);                      // an even glide: equal steps in pitch
                phase += f / SR; phase -= Math.floor(phase);
                double sine = Math.sin(2 * Math.PI * phase), sq = phase < 0.5 ? 1 : -1;
                double v = sine * (1 - square) + sq * 0.5 * square;
                double env = Math.min(1, Math.min(i / (0.006 * SR), (len - i) / (0.02 * SR)));
                out[n] += (float) (v * amp * env);
            }
        }

        void silence(double dur) { n = Math.min(out.length, n + (int) (dur * SR)); }

        short[] finish() {
            short[] pcm = new short[n];
            for (int i = 0; i < n; i++) pcm[i] = (short) Math.round(Math.max(-1, Math.min(1, out[i])) * 0.7 * 32767);
            return pcm;
        }
    }

    /** A few quick beeps and boops: random pitches, some gliding up, some down. */
    static short[] spaceLine() {
        Tones t = new Tones();
        int count = 2 + RND.nextInt(3);
        for (int k = 0; k < count; k++) {
            double base = 380 + RND.nextInt(900);
            double end = base * (RND.nextBoolean() ? 1.0 : (RND.nextBoolean() ? 1.5 : 0.65));
            t.beep(0.07 + RND.nextDouble() * 0.09, base, end, 0.8, RND.nextDouble() < 0.4 ? 0.5 : 0.0);
            t.silence(0.03 + RND.nextDouble() * 0.05);
        }
        return t.finish();
    }

    /** One long happy boop that swoops up and down, ending with a little trill. */
    static short[] weeeLine() {
        Tones t = new Tones();
        t.beep(0.30, 350, 1100, 0.8, 0.0);
        t.beep(0.30, 1100, 450, 0.8, 0.0);
        t.silence(0.04);
        t.beep(0.05, 900, 900, 0.7, 0.3);
        t.silence(0.02);
        t.beep(0.05, 1200, 1200, 0.7, 0.3);
        return t.finish();
    }

}
