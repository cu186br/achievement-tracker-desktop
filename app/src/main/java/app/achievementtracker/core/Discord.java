package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Posts to a Discord webhook. */
public final class Discord {
    private Discord() { }

    public static boolean looksLikeWebhook(String url) {
        return url != null && url.trim().matches("https://(?:(?:canary|ptb)\\.)?(?:discord|discordapp)\\.com/api(?:/v\\d+)?/webhooks/\\d+/[\\w-]+.*");
    }

    /**
     * Sends one alert using the look saved in settings: sender name and picture, short posts, hidden fields, no image,
     * colours per kind of post and a role to mention on finished games (all optional).
     */
    /** Where a post of this kind goes: price posts use their own webhook when one is set, everything else (and prices without it) the main one. */
    public static String hookFor(Store s, String kind) {
        if (Alerts.SALE.equals(kind)) {
            String sale = s.pref("dc_url_sale", "").trim();
            if (!sale.isEmpty()) return sale;
        }
        return s.pref("dc_url", "").trim();
    }

    /** Sends an alert to a Discord webhook, leaving out the fields the person switched off in Settings. */
    public static void send(Http http, String webhook, Store s, Alerts.Alert a) throws ApiException {
        boolean compact = "1".equals(s.pref("dl_compact", "0"));
        java.util.Set<String> hide = new java.util.HashSet<>();
        if ("0".equals(s.pref("dl_hours", "1"))) hide.add("Hours played");
        if ("0".equals(s.pref("dl_hardcore", "1"))) hide.add("Hardcore");
        if ("0".equals(s.pref("dl_games", "1"))) hide.add("Completed games");
        if ("0".equals(s.pref("dl_details", "1"))) { hide.add("Console"); hide.add("Achievements"); }
        String col = s.pref("dl_color_" + a.kind, "").trim();
        if (!ThemeMath.isHex(col)) col = s.pref("dl_color_" + Alerts.group(a.kind), "").trim();
        int color = ThemeMath.isHex(col) ? ThemeMath.parse(col) : a.color;
        String title = a.title, tpl = s.pref("dl_title_" + a.kind, "").trim();
        if (!tpl.isEmpty()) title = fill(tpl, a);
        String body = a.text;
        if (compact && !a.summary.isEmpty()) body = body.isEmpty() ? a.summary : body + "\n" + a.summary;
        Alerts.Alert b = new Alerts.Alert(a.kind, title, body, color);
        boolean skipped = false;
        if (!compact) for (int i = 0; i < a.fields.size(); i++) {
            String fname = a.fields.get(i)[0];
            boolean more = fname.equals("\u200b");                        // the rest of the field above it (a long list of achievements)
            if (more ? skipped : hide.contains(fname)) { skipped = true; continue; }
            skipped = false;
            b.field(fname, a.fields.get(i)[1], i < a.wide.size() && a.wide.get(i));
        }
        if (Alerts.COMPLETE.equals(a.kind)) { if (!"0".equals(s.pref("dl_banner", "1"))) { b.image = a.image; b.thumb = a.thumb; } }     // 100% posts: the banner has its own switch
        else if (!compact && !"none".equals(s.pref("dl_image", "default"))) { b.image = a.image; b.thumb = a.thumb; }
        b.footer = a.footer;
        b.timestamp = a.timestamp;
        b.url = a.url;
        String role = s.pref("dl_role_" + a.kind, "").trim();
        if (role.isEmpty() && Alerts.group(a.kind).equals("complete")) role = s.pref("dl_role", "").trim();      // the older single setting
        StringBuilder problem = new StringBuilder();
        String content = mentions(http, s, role, problem);
        post(http, webhook, s.pref("dc_name", "Achievement Tracker"), s.pref("dl_avatar", "").trim(), content, b);
        if (problem.length() > 0) throw new ApiException(problem.toString(), 0);      // the post went out, just without that ping
    }

    /**
     * Turns what you typed into role pings. Entries are separated by commas (role ids may also be separated by spaces). Each can be a role id,
     * a pasted mention, everyone, here, or a role name; names are looked up with the bot token and server id from the settings.
     */
    public static String mentions(Http http, Store s, String text, StringBuilder problem) {
        StringBuilder out = new StringBuilder();
        if (text == null) return "";
        List<String> parts = new ArrayList<>();
        if (text.contains(",")) { for (String p : text.split(",")) parts.add(p.trim()); }
        else if (text.trim().matches("(<@&\\d+>|\\d+)([\\s]+(<@&\\d+>|\\d+))*")) { for (String p : text.trim().split("\\s+")) parts.add(p); }
        else parts.add(text.trim());
        for (String raw : parts) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            String id = null;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<@&(\\d+)>").matcher(t);
            String low = t.toLowerCase(java.util.Locale.ROOT).replaceFirst("^@", "");
            if (m.matches()) id = m.group(1);
            else if (t.matches("\\d+")) id = t;
            else if (low.equals("everyone") || low.equals("here")) { if (out.length() > 0) out.append(' '); out.append('@').append(low); continue; }
            else {
                try { id = roleId(http, s, low); }
                catch (ApiException e) { problem.append(e.getMessage()).append(' '); continue; }
                if (id == null) { problem.append("There is no role called \"").append(t.replaceFirst("^@", "")).append("\" in your server (check the spelling and the bot's server id). "); continue; }
            }
            if (out.length() > 0) out.append(' ');
            out.append("<@&").append(id).append('>');
        }
        return out.toString();
    }

    private static final String ROLES = "dc_roles";

    /** Reads the server's roles again (for the settings test button). Returns how many there are. */
    public static int refreshRoles(Http http, Store s) throws ApiException {
        s.setPref(ROLES, "{}");
        roleId(http, s, "\u0000");
        return readRoles(s).size();
    }

    /** The id of the role with this name (lower case), from what was saved or from Discord. Null when there is no such role. */
    static String roleId(Http http, Store s, String lowName) throws ApiException {
        Map<String, Object> have = readRoles(s);
        if (have.containsKey(lowName)) return Json.str(have.get(lowName), null);
        String token = s.pref("dc_bot", "").trim(), guild = s.pref("dc_guild", "").trim();
        if (token.isEmpty() || !guild.matches("\\d+")) throw new ApiException("To mention a role by name, add your Discord bot token and server id in Settings > Discord (or type the role's number instead).", 0);
        Http.Response r;
        try { r = http.send("GET", "https://discord.com/api/v10/guilds/" + guild + "/roles", java.util.Collections.singletonMap("Authorization", "Bot " + token), null, null); }
        catch (IOException e) { throw new ApiException("Could not reach Discord to look up the role: " + e.getMessage(), 0); }
        if (r.code == 401) throw new ApiException("Discord did not accept the bot token. Copy it again from the Developer Portal (Bot > Reset Token).", 401);
        if (r.code == 403 || r.code == 404) throw new ApiException("The bot can not see that server. Invite the bot to your server and check the server id.", r.code);
        if (r.code == 429) throw new ApiException("Discord says slow down. Try again in a minute.", 429);
        if (r.code != 200) throw new ApiException("Discord error looking up roles (code " + r.code + ").", r.code);
        Map<String, Object> found = new LinkedHashMap<>();
        try { for (Object o : Json.list(Json.parse(r.body))) { Map<String, Object> m = Json.map(o); String n = Json.str(m.get("name"), "").toLowerCase(java.util.Locale.ROOT); if (!n.isEmpty()) found.put(n, Json.str(m.get("id"), "")); } }
        catch (IllegalArgumentException e) { throw new ApiException("Discord sent something unreadable.", 0); }
        s.setPref(ROLES, Json.write(found));
        return found.containsKey(lowName) ? Json.str(found.get(lowName), null) : null;
    }

    private static Map<String, Object> readRoles(Store s) {
        try { return Json.map(Json.parse(s.pref(ROLES, "{}"))); } catch (RuntimeException e) { return new LinkedHashMap<>(); }
    }

    /** Puts the values into a custom title such as "{game} finished ({done}/{total}, {pct}%)". Values that do not apply to a post become empty. */
    public static String fill(String template, Alerts.Alert a) {
        String out = template;
        for (String k : new String[]{"game", "done", "total", "pct", "name", "console"}) {
            String v = a.vars.get(k);
            out = out.replace("{" + k + "}", v == null ? "" : v);
        }
        out = out.trim();
        return out.isEmpty() ? a.title : (out.length() > 250 ? out.substring(0, 250) : out);
    }

    /** Sends one alert as an embed. Throws with a plain message when Discord refuses. */
    public static void send(Http http, String webhook, String senderName, Alerts.Alert a) throws ApiException {
        post(http, webhook, senderName, "", "", a);
    }

    /** Posts one embed to the webhook; checks first that the link looks like a Discord webhook. */
    private static void post(Http http, String webhook, String senderName, String avatar, String content, Alerts.Alert a) throws ApiException {
        if (!looksLikeWebhook(webhook)) throw new ApiException("That does not look like a Discord webhook link.", 0);
        Map<String, Object> embed = new LinkedHashMap<>();
        embed.put("title", a.title);
        if (!a.text.isEmpty()) embed.put("description", a.text);
        embed.put("color", a.color);
        if (!a.fields.isEmpty()) {
            List<Object> fs = new ArrayList<>();
            int k = 0;
            for (String[] f : a.fields) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", f[0]);
                m.put("value", f[1]);
                m.put("inline", !(k < a.wide.size() && a.wide.get(k)));
                fs.add(m);
                k++;
            }
            embed.put("fields", fs);
        }
        if (!a.footer.isEmpty()) embed.put("footer", java.util.Collections.singletonMap("text", a.footer));
        if (!a.timestamp.isEmpty()) embed.put("timestamp", a.timestamp);
        if (!a.image.isEmpty()) embed.put(a.thumb ? "thumbnail" : "image", java.util.Collections.singletonMap("url", a.image));
        if (!a.url.isEmpty()) embed.put("url", a.url);
        Map<String, Object> body = new LinkedHashMap<>();
        if (senderName != null && !senderName.trim().isEmpty()) body.put("username", senderName.trim());
        if (avatar.startsWith("https://")) body.put("avatar_url", avatar);
        if (!content.isEmpty()) body.put("content", content);
        List<Object> embeds = new ArrayList<>();
        embeds.add(embed);
        body.put("embeds", embeds);
        Http.Response r;
        try { r = http.send("POST", webhook.trim(), null, "application/json", Json.write(body)); }
        catch (IOException e) { throw new ApiException("Could not reach Discord: " + e.getMessage(), 0); }
        if (r.code == 429) throw new ApiException("Discord says slow down. Try again in a minute.", 429);
        if (r.code == 404 || r.code == 401) throw new ApiException("Discord says that webhook does not exist any more. Make a new one.", r.code);
        if (r.code >= 400) throw new ApiException("Discord error (code " + r.code + ").", r.code);
    }
}
