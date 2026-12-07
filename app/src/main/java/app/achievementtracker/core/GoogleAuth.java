package app.achievementtracker.core;

import java.io.IOException;
import java.util.Map;

/** Gets (and reuses) an access token for a service account. */
public final class GoogleAuth {
    private final Http http;
    private final ServiceAccount account;
    private String token = "";
    private long expires;

    public GoogleAuth(Http http, ServiceAccount account) {
        this.http = http;
        this.account = account;
    }

    public ServiceAccount account() { return account; }

    public String token() throws GoogleException {
        long now = System.currentTimeMillis() / 1000;
        if (!token.isEmpty() && now < expires - 60) return token;
        String body = "grant_type=" + SteamClient.enc("urn:ietf:params:oauth:grant-type:jwt-bearer") + "&assertion=" + SteamClient.enc(account.jwt(now));
        Http.Response r;
        try { r = http.send("POST", account.tokenUri, null, "application/x-www-form-urlencoded", body); }
        catch (IOException e) { throw new GoogleException("Could not reach Google: " + e.getMessage(), 0); }
        Map<String, Object> m;
        try { m = Json.map(Json.parse(r.body)); } catch (IllegalArgumentException e) { throw new GoogleException("Google sent something unreadable (code " + r.code + ").", r.code); }
        String t = Json.str(m.get("access_token"), "");
        if (r.code != 200 || t.isEmpty()) {
            String why = Json.str(m.get("error_description"), Json.str(m.get("error"), "code " + r.code));
            throw new GoogleException("Google refused the key file: " + why + ". Check the device clock is right and that the key has not been deleted.", r.code);
        }
        token = t;
        expires = now + Json.lng(m.get("expires_in"), 3600);
        return token;
    }
}
