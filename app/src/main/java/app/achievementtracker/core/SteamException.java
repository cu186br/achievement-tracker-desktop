package app.achievementtracker.core;

/** A problem talking to Steam. */
public class SteamException extends ApiException {
    public SteamException(String message, int code) { super(message, code); }
}
