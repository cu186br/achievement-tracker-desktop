package app.achievementtracker.desktop;

import app.achievementtracker.core.MarkdownLite;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

/**
 * The Notes tab: a text box with a small toolbar (bold, italic, underline, strikethrough, lists, checkboxes, link) and a live preview beside it.
 * The note is plain text with a little markdown, so notes written before this tab existed open unchanged. It saves a moment after you stop typing,
 * with the Save button, and when the window closes.
 */
final class NotesTab {
    private NotesTab() { }

    /** saveOut[0] is filled with a Runnable that saves right now (the game card calls it when it closes). */
    static JComponent build(final Ctx ctx, final Store store, final String noteKey, Runnable[] saveOut) {
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 18);
        final JTextArea note = new JTextArea(store.pref(noteKey, ""));
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setFont(Look.f(13, false));
        note.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.45)));
        note.setForeground(Look.c(Look.text));
        note.setCaretColor(Look.c(Look.text));
        note.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        note.setTabSize(2);

        final JEditorPane view = new JEditorPane();
        view.setEditable(false);
        view.setOpaque(true);
        view.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.25)));
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet css = new StyleSheet();
        String fg = String.format("#%06x", Look.text & 0xffffff), acc = String.format("#%06x", Look.acc & 0xffffff);
        css.addRule("body{font-family:" + Look.f(13, false).getFamily() + ";font-size:" + Math.round(13 * Look.scale) + "pt;color:" + fg + ";margin:8px}");
        css.addRule("h2{font-size:" + Math.round(18 * Look.scale) + "pt;color:" + fg + ";margin-top:6px;margin-bottom:4px}");
        css.addRule("h3{font-size:" + Math.round(15 * Look.scale) + "pt;color:" + fg + ";margin-top:6px;margin-bottom:4px}");
        css.addRule("h4{font-size:" + Math.round(13 * Look.scale) + "pt;color:" + fg + ";margin-top:6px;margin-bottom:4px}");
        css.addRule("a{color:" + acc + "}");
        css.addRule("p{margin-top:2px;margin-bottom:2px}");
        css.addRule("ul,ol{margin-top:2px;margin-bottom:2px;margin-left:26px}");
        kit.setStyleSheet(css);
        view.setEditorKit(kit);
        view.addHyperlinkListener(e -> { if (e.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) GameInfo.open(e.getURL().toString()); });
        final Runnable draw = () -> { view.setText("<html><body>" + (note.getText().trim().isEmpty() ? "<p><i>No notes yet. Press Edit to write one.</i></p>" : MarkdownLite.toHtml(note.getText())) + "</body></html>"); view.setCaretPosition(0); };
        draw.run();

        final Runnable saveNow = () -> { if (!note.getText().equals(store.pref(noteKey, ""))) { store.setPref(noteKey, note.getText()); ctx.changed(); } };
        final Timer later = new Timer(1500, e -> saveNow.run());
        later.setRepeats(false);
        note.getDocument().addDocumentListener(new DocumentListener() {
            void go() { draw.run(); later.restart(); }
            @Override public void insertUpdate(DocumentEvent e) { go(); }
            @Override public void removeUpdate(DocumentEvent e) { go(); }
            @Override public void changedUpdate(DocumentEvent e) { go(); }
        });

        // ---- keys: Enter continues a list, Ctrl+B / I / U format the selection
        note.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "note-enter");
        note.getActionMap().put("note-enter", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { enter(note); }
        });
        bind(note, KeyEvent.VK_B, "**", "**");
        bind(note, KeyEvent.VK_I, "_", "_");
        bind(note, KeyEvent.VK_U, "<u>", "</u>");

        // ---- toolbar (shown only while editing)
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        bar.setOpaque(false);
        bar.add(tool("B", "Bold (Ctrl+B)", true, e -> wrap(note, "**", "**")));
        bar.add(tool("I", "Italic (Ctrl+I)", false, e -> wrap(note, "_", "_")));
        bar.add(tool("U", "Underline (Ctrl+U)", false, e -> wrap(note, "<u>", "</u>")));
        bar.add(tool("S", "Strikethrough", false, e -> wrap(note, "~~", "~~")));
        bar.add(tool("\u2022 List", "Bulleted list", false, e -> prefix(note, "- ", false)));
        bar.add(tool("1. List", "Numbered list", false, e -> prefix(note, "1. ", true)));
        bar.add(tool("[ ] To-do", "Checkbox list", false, e -> prefix(note, "- [ ] ", false)));
        bar.add(tool("Heading", "Heading", false, e -> prefix(note, "# ", false)));
        bar.add(tool("Link", "Link", false, e -> wrap(note, "[", "](https://)")));

        // ---- the notes as they look fill the tab; Edit opens the text box on the right
        final JScrollPane vsp = Look.scroll(view);
        vsp.getViewport().setBackground(view.getBackground());
        final JScrollPane nsp = Look.scroll(note);
        nsp.getViewport().setBackground(note.getBackground());
        final JPanel editor = new JPanel(new BorderLayout(0, 8));
        editor.setOpaque(false);
        editor.add(bar, BorderLayout.NORTH);
        editor.add(nsp, BorderLayout.CENTER);
        final JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(vsp, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);

        final JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        head.add(Look.label("Notes", 16, Look.text, true), BorderLayout.CENTER);
        final JPanel south = new JPanel(new BorderLayout(10, 0));
        south.setOpaque(false);
        south.add(Look.label("Type - or 1. to start a list, **bold** or _italic_, or use the buttons. It saves as you type.", 11, Look.muted, false), BorderLayout.CENTER);
        final JButton[] edit = new JButton[1];
        final boolean[] editing = {false};
        final Runnable[] flip = new Runnable[1];
        flip[0] = () -> {
            editing[0] = !editing[0];
            center.removeAll();
            if (editing[0]) {
                JPanel both = new JPanel(new GridLayout(1, 2, 12, 0));
                both.setOpaque(false);
                both.add(vsp);
                both.add(editor);
                center.add(both, BorderLayout.CENTER);
                south.setVisible(true);
            } else {
                saveNow.run();
                center.add(vsp, BorderLayout.CENTER);
                south.setVisible(false);
            }
            head.remove(edit[0]);
            edit[0] = Look.button(editing[0] ? "Done" : "Edit", !editing[0], e -> flip[0].run());
            head.add(edit[0], BorderLayout.EAST);
            head.revalidate();
            head.repaint();
            center.revalidate();
            center.repaint();
            if (editing[0]) SwingUtilities.invokeLater(() -> note.requestFocusInWindow());
        };
        edit[0] = Look.button("Edit", true, e -> flip[0].run());
        head.add(edit[0], BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        south.add(Look.button("Save", true, e -> { saveNow.run(); ctx.say("Saved"); }), BorderLayout.EAST);
        south.setVisible(false);
        card.add(south, BorderLayout.SOUTH);
        saveOut[0] = saveNow;
        return card;
    }

    private static JButton tool(String label, String tip, boolean bold, java.awt.event.ActionListener l) {
        JButton b = Look.button(label, false, l);
        b.setToolTipText(tip);
        b.setPreferredSize(new Dimension(Math.max(Math.round(40 * Look.scale), b.getPreferredSize().width - 8), Math.round(32 * Look.scale)));
        return b;
    }

    private static void bind(final JTextArea t, int key, final String open, final String close) {
        String id = "fmt-" + key;
        t.getInputMap().put(KeyStroke.getKeyStroke(key, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), id);
        t.getActionMap().put(id, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { wrap(t, open, close); } });
    }

    /** Puts marks around the selection (or around nothing, with the caret between them) and keeps the focus in the box. */
    static void wrap(JTextArea t, String open, String close) {
        int a = t.getSelectionStart(), b = t.getSelectionEnd();
        String sel = t.getSelectedText() == null ? "" : t.getSelectedText();
        if (sel.startsWith(open) && sel.endsWith(close) && sel.length() >= open.length() + close.length()) {        // already marked: take the marks off again
            t.replaceRange(sel.substring(open.length(), sel.length() - close.length()), a, b);
            t.select(a, a + sel.length() - open.length() - close.length());
        } else {
            t.replaceRange(open + sel + close, a, b);
            if (sel.isEmpty()) t.setCaretPosition(a + open.length()); else t.select(a + open.length(), a + open.length() + sel.length());
        }
        t.requestFocusInWindow();
    }

    /** Starts every selected line (or the caret's line) with a list marker; a numbered list counts up. Lines that already have it lose it. */
    static void prefix(JTextArea t, String mark, boolean numbered) {
        try {
            int from = t.getLineOfOffset(t.getSelectionStart()), to = t.getLineOfOffset(Math.max(t.getSelectionStart(), t.getSelectionEnd() - (t.getSelectionEnd() > t.getSelectionStart() && endsLine(t) ? 1 : 0)));
            int start = t.getLineStartOffset(from), end = t.getLineEndOffset(to);
            String[] lines = t.getText(start, end - start).split("\n", -1);
            boolean tail = end - start > 0 && t.getText(start, end - start).endsWith("\n");
            StringBuilder out = new StringBuilder();
            int n = 1;
            boolean allMarked = true;
            for (int i = 0; i < lines.length - (tail ? 1 : 0); i++) if (!lines[i].startsWith(numbered ? "1. " : mark)) allMarked = false;
            for (int i = 0; i < lines.length; i++) {
                boolean last = i == lines.length - 1;
                String ln = lines[i];
                if (!(last && tail)) {
                    if (allMarked) ln = ln.substring(numbered ? ln.indexOf(". ") + 2 : mark.length());
                    else ln = (numbered ? (n++) + ". " : mark) + ln;
                }
                out.append(ln);
                if (!last) out.append("\n");
            }
            t.replaceRange(out.toString(), start, end);
        } catch (BadLocationException e) { /* the lines changed under us: nothing to do */ }
        t.requestFocusInWindow();
    }

    private static boolean endsLine(JTextArea t) {
        try { return t.getText(t.getSelectionEnd() - 1, 1).equals("\n"); } catch (BadLocationException e) { return false; }
    }

    /** Enter: continues a list with the next marker, ends a list on an empty marker, and otherwise starts a new line. */
    static void enter(JTextArea t) {
        try {
            int pos = t.getSelectionStart();
            int line = t.getLineOfOffset(pos);
            int ls = t.getLineStartOffset(line);
            String before = t.getText(ls, pos - ls);
            String next = pos == t.getSelectionEnd() ? MarkdownLite.continueList(before) : null;
            if (next == null) { t.replaceRange("\n", t.getSelectionStart(), t.getSelectionEnd()); return; }
            if (next.isEmpty()) { t.replaceRange("", ls, pos); return; }                    // an empty list line: Enter ends the list
            t.insert("\n" + next, pos);
        } catch (BadLocationException e) { t.replaceRange("\n", t.getSelectionStart(), t.getSelectionEnd()); }
    }
}
