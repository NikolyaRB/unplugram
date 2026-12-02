package org.telegram.messenger.focus;

import java.util.TimeZone;

/** Account-wide policy, shared by navigation and the live foreground session. */
public final class FocusAccess {
    public static final long EMERGENCY_MILLIS = 5 * 60_000L;
    private FocusAccess() { }

    public static FocusPolicy.Reason evaluate(boolean controls, boolean temporary, boolean channel,
            int channelMinutes, long channelUsed, FocusRule rule, long dialogUsed, long now, TimeZone zone) {
        if (!controls || temporary) return FocusPolicy.Reason.NONE;
        FocusPolicy.Reason personal = FocusPolicy.evaluate(rule, dialogUsed, now, zone);
        if (personal != FocusPolicy.Reason.NONE) return personal;
        return channel && channelMinutes > 0 && channelUsed >= channelMinutes * 60_000L
                ? FocusPolicy.Reason.CHANNEL_BUDGET : FocusPolicy.Reason.NONE;
    }

    public static boolean temporaryActive(long wallStart, long elapsedStart, long wall, long elapsed) {
        if (wallStart <= 0 || elapsedStart < 0) return false;
        long wallDelta = wall - wallStart;
        long elapsedDelta = elapsed - elapsedStart;
        return wallDelta >= 0 && elapsedDelta >= 0 && wallDelta < EMERGENCY_MILLIS
                && elapsedDelta < EMERGENCY_MILLIS && Math.abs(wallDelta - elapsedDelta) < 5_000;
    }
}
