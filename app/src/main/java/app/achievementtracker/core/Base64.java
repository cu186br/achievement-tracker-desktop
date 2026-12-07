package app.achievementtracker.core;

/** Our own Base64 (older phones lack java.util.Base64). */
public final class Base64 {
    private Base64() { }

    private static final String STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    /** URL-safe encoding without padding, as JWTs use. */
    public static String encodeUrl(byte[] in) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < in.length; i += 3) {
            int b0 = in[i] & 255, b1 = i + 1 < in.length ? in[i + 1] & 255 : 0, b2 = i + 2 < in.length ? in[i + 2] & 255 : 0;
            sb.append(STD.charAt(b0 >> 2));
            sb.append(STD.charAt(((b0 & 3) << 4) | (b1 >> 4)));
            if (i + 1 < in.length) sb.append(STD.charAt(((b1 & 15) << 2) | (b2 >> 6)));
            if (i + 2 < in.length) sb.append(STD.charAt(b2 & 63));
        }
        return sb.toString().replace('+', '-').replace('/', '_');
    }

    /** Decodes standard or URL-safe Base64, ignoring spaces, line breaks and padding. */
    public static byte[] decode(String s) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buf = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '-') ch = '+';
            if (ch == '_') ch = '/';
            int v = STD.indexOf(ch);
            if (v < 0) continue;
            buf = (buf << 6) | v;
            bits += 6;
            if (bits >= 8) { bits -= 8; out.write((buf >> bits) & 255); }
        }
        return out.toByteArray();
    }
}
