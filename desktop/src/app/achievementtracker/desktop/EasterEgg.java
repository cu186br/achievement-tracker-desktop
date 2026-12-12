package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/** Hidden key sequences. Keep the secret: nothing in the app mentions them. */
final class EasterEgg {
    private EasterEgg() { }

    /** Matches a key sequence one key at a time. */
    static final class Seq {
        private final int[] keys; private int at;
        Seq(int... keys) { this.keys = keys; }
        boolean feed(int code) {
            if (code == keys[at]) { at++; if (at == keys.length) { at = 0; return true; } return false; }
            at = code == keys[0] ? 1 : 0;
            return false;
        }
    }

    /** True when the person switched the hidden games and secrets off in Settings. */
    static boolean off(Store store) { return "1".equals(store.pref("eggs_off", "0")); }

    static void install(JFrame frame, Store store) {
        Seq konami = new Seq(KeyEvent.VK_UP, KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT,
                KeyEvent.VK_RIGHT, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_B, KeyEvent.VK_A);
        Seq neo = new Seq(KeyEvent.VK_N, KeyEvent.VK_E, KeyEvent.VK_O);
        Seq rocks = new Seq(KeyEvent.VK_A, KeyEvent.VK_S, KeyEvent.VK_T, KeyEvent.VK_E, KeyEvent.VK_R, KeyEvent.VK_O, KeyEvent.VK_I, KeyEvent.VK_D, KeyEvent.VK_S);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED || !frame.isActive()) return false;
            if (e.getComponent() instanceof javax.swing.text.JTextComponent || off(store)) return false;
            if (Invaders.active() || Asteroids.active() || Neo.active() || Lantern.active()) return false;
            int k = e.getKeyCode();
            boolean a = konami.feed(k), b = rocks.feed(k), c = neo.feed(k);
            if (a) Invaders.open(frame, store);
            else if (b) Asteroids.open(frame, store);
            else if (c) Neo.open(frame);
            return false;
        });
    }
}
