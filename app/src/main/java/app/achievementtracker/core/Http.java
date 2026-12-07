package app.achievementtracker.core;

import java.io.IOException;
import java.util.Map;

/** The only way the core talks to the network. The phone uses HttpURLConnection; the tests use a fake. */
public interface Http {
    final class Response {
        public final int code;
        public final String body;
        public Response(int code, String body) { this.code = code; this.body = body == null ? "" : body; }
    }

    Response get(String url) throws IOException;

    Response post(String url, String jsonBody) throws IOException;

    /** Any request: method, extra headers (may be null), content type (may be null) and body (may be null). */
    Response send(String method, String url, Map<String, String> headers, String contentType, String body) throws IOException;
}
