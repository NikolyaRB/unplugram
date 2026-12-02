package org.telegram.messenger.focus;

import java.util.Locale;

/** A daily allowance. The nearest exhausted allowance determines the chat badge. */
public final class FocusBudget {
    public enum Scope { NONE, CHAT, CHANNELS }
    public final Scope scope;
    public final long limitMillis, usedMillis, remainingMillis;
    public final int percent;

    private FocusBudget(Scope scope, int minutes, long used) {
        this.scope = scope;
        limitMillis = minutes * 60_000L;
        usedMillis = Math.max(0, used);
        remainingMillis = Math.max(0, limitMillis - usedMillis);
        percent = limitMillis == 0 ? 0 : (int) Math.min(100, (remainingMillis * 100 + limitMillis - 1) / limitMillis);
    }

    public boolean limited() { return scope != Scope.NONE; }
    public static FocusBudget channels(int minutes, long used) {
        return new FocusBudget(minutes > 0 ? Scope.CHANNELS : Scope.NONE, minutes, used);
    }
    public static FocusBudget choose(FocusRule rule, long chatUsed, boolean channel, int channelMinutes, long channelsUsed) {
        FocusBudget personal = new FocusBudget(rule.enabled && rule.dailyLimitMinutes > 0 ? Scope.CHAT : Scope.NONE,
                rule.enabled ? rule.dailyLimitMinutes : 0, chatUsed);
        FocusBudget shared = channels(channel ? channelMinutes : 0, channelsUsed);
        if (!personal.limited()) return shared;
        if (!shared.limited()) return personal;
        return personal.remainingMillis <= shared.remainingMillis ? personal : shared;
    }
    public static String usedClock(long millis) { return clock(Math.max(0, millis) / 1000); }
    public static String remainingClock(long millis) { return clock((Math.max(0, millis) + 999) / 1000); }
    private static String clock(long seconds) {
        return seconds >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }
}
