package app.achievementtracker.core;

/** A problem talking to RetroAchievements. */
public class RaException extends ApiException {
    public RaException(String message, int code) { super(message, code); }
}
