package app.achievementtracker.core;

/** A problem talking to Google. */
public class GoogleException extends ApiException {
    public GoogleException(String message, int code) { super(message, code); }
}
