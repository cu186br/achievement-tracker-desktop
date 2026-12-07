package app.achievementtracker.core;

/** A problem talking to a web service, with a message fit to show to the person. */
public class ApiException extends Exception {
    public final int code;

    public ApiException(String message, int code) {
        super(message);
        this.code = code;
    }

    public boolean rateLimited() { return code == 429; }
}
