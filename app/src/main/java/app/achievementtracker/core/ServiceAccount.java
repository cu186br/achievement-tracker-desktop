package app.achievementtracker.core;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.LinkedHashMap;
import java.util.Map;

/** A Google service account, read from the JSON key file Google gives you. */
public final class ServiceAccount {
    public final String email;
    public final String tokenUri;
    private final PrivateKey key;

    private ServiceAccount(String email, String tokenUri, PrivateKey key) {
        this.email = email;
        this.tokenUri = tokenUri;
        this.key = key;
    }

    public static ServiceAccount parse(String json) throws GoogleException {
        Map<String, Object> m;
        try { m = Json.map(Json.parse(json == null ? "" : json.trim())); } catch (IllegalArgumentException e) {
            throw new GoogleException("That is not a valid key file. Paste the whole JSON file Google gave you.", 0);
        }
        String email = Json.str(m.get("client_email"), ""), pem = Json.str(m.get("private_key"), "");
        if (email.isEmpty() || pem.isEmpty()) throw new GoogleException("The key file has no client_email or private_key. Make sure it is a service account key (type: service_account).", 0);
        String uri = Json.str(m.get("token_uri"), "https://oauth2.googleapis.com/token");
        try {
            String body = pem.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "");
            PrivateKey k = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(body)));
            return new ServiceAccount(email, uri, k);
        } catch (Exception e) {
            throw new GoogleException("The private key in the file could not be read.", 0);
        }
    }

    /** A signed one-hour request for an access token. */
    public String jwt(long nowSec) throws GoogleException {
        try {
            Map<String, Object> head = new LinkedHashMap<>();
            head.put("alg", "RS256");
            head.put("typ", "JWT");
            Map<String, Object> claim = new LinkedHashMap<>();
            claim.put("iss", email);
            claim.put("scope", "https://www.googleapis.com/auth/spreadsheets");
            claim.put("aud", tokenUri);
            claim.put("iat", nowSec);
            claim.put("exp", nowSec + 3600);
            String unsigned = Base64.encodeUrl(Json.write(head).getBytes("UTF-8")) + "." + Base64.encodeUrl(Json.write(claim).getBytes("UTF-8"));
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(key);
            sig.update(unsigned.getBytes("UTF-8"));
            return unsigned + "." + Base64.encodeUrl(sig.sign());
        } catch (Exception e) {
            throw new GoogleException("Could not sign the request with the key file.", 0);
        }
    }
}
