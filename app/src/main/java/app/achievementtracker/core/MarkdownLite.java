package app.achievementtracker.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The small bit of markdown the notes understand, turned into plain HTML that Swing can draw: headings (# ## ###), **bold**, _italic_,
 * ~~strikethrough~~, &lt;u&gt;underline&lt;/u&gt;, bullet lists (- or *), numbered lists (1.), checkboxes (- [ ] and - [x]) and [links](address).
 * Everything else is shown as typed. Also knows what a list line should continue with when Enter is pressed.
 */
public final class MarkdownLite {
    private MarkdownLite() { }

    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("(?<![\\w*])_(.+?)_(?![\\w*])");
    private static final Pattern STRIKE = Pattern.compile("~~(.+?)~~");
    private static final Pattern UNDER = Pattern.compile("&lt;u&gt;(.+?)&lt;/u&gt;");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\((https?://[^\\s)]+)\\)");
    private static final Pattern BULLET = Pattern.compile("^(\\s*)([-*])\\s+(.*)$");
    private static final Pattern NUMBER = Pattern.compile("^(\\s*)(\\d{1,6})\\.\\s+(.*)$");
    private static final Pattern CHECK = Pattern.compile("^(\\s*)[-*]\\s+\\[([ xX])\\]\\s+(.*)$");
    private static final Pattern HEAD = Pattern.compile("^(#{1,3})\\s+(.*)$");

    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    /** One line of text with its inline marks (bold, italic, strikethrough, underline, links) turned into tags. */
    public static String inline(String text) {
        String t = esc(text);
        t = BOLD.matcher(t).replaceAll("<b>$1</b>");
        t = ITALIC.matcher(t).replaceAll("<i>$1</i>");
        t = STRIKE.matcher(t).replaceAll("<s>$1</s>");
        t = UNDER.matcher(t).replaceAll("<u>$1</u>");
        Matcher m = LINK.matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("<a href=\"" + m.group(2) + "\">" + m.group(1) + "</a>"));
        m.appendTail(sb);
        return sb.toString();
    }

    /** The whole note as HTML (without the html and body tags). */
    public static String toHtml(String md) {
        StringBuilder out = new StringBuilder();
        String open = "";                                              // "ul", "ol" or ""
        for (String line : (md == null ? "" : md).split("\r?\n", -1)) {
            Matcher chk = CHECK.matcher(line), bul = BULLET.matcher(line), num = NUMBER.matcher(line), head = HEAD.matcher(line);
            String want = chk.matches() || bul.matches() ? "ul" : "";
            if (!want.equals(open)) {
                if (!open.isEmpty()) out.append("</").append(open).append(">");
                if (!want.isEmpty()) out.append("<").append(want).append(">");
                open = want;
            }
            if (chk.matches()) {
                boolean done = !chk.group(2).equals(" ");
                out.append("<li>").append(done ? "[x] " : "[ ] ").append(done ? "<s>" : "").append(inline(chk.group(3))).append(done ? "</s>" : "").append("</li>");
            } else if (bul.matches()) out.append("<li>").append(inline(bul.group(3))).append("</li>");
            else if (num.matches()) out.append("<p>&nbsp;&nbsp;&nbsp;").append(num.group(2)).append(". ").append(inline(num.group(3))).append("</p>");
            else if (head.matches()) out.append("<h").append(head.group(1).length() + 1).append(">").append(inline(head.group(2))).append("</h").append(head.group(1).length() + 1).append(">");
            else if (line.trim().isEmpty()) out.append("<br>");
            else out.append("<p>").append(inline(line)).append("</p>");
        }
        if (!open.isEmpty()) out.append("</").append(open).append(">");
        return out.toString();
    }

    /**
     * What the next line should start with after Enter is pressed at the end of this one: the same bullet, the next number, or a fresh checkbox.
     * "" means "stop the list": the line was a list line with nothing after its marker, so Enter ends the list instead.
     * null means the line is not a list line at all (Enter behaves as usual).
     */
    public static String continueList(String line) {
        Matcher chk = CHECK.matcher(line), bul = BULLET.matcher(line), num = NUMBER.matcher(line);
        if (chk.matches()) return chk.group(3).trim().isEmpty() ? "" : chk.group(1) + "- [ ] ";
        if (bul.matches()) return bul.group(3).trim().isEmpty() ? "" : bul.group(1) + bul.group(2) + " ";
        if (num.matches()) return num.group(3).trim().isEmpty() ? "" : num.group(1) + (Integer.parseInt(num.group(2)) + 1) + ". ";
        return null;
    }
}
