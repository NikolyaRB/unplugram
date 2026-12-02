package org.telegram.messenger.focus;

/** A local rule for one (account, dialog). Weekdays are Monday=bit 0 to Sunday=bit 6. */
public final class FocusRule {
    public final boolean enabled;
    public final int dailyLimitMinutes;
    public final boolean scheduleEnabled;
    public final int startMinute;
    public final int endMinute;
    public final int weekdays;

    public FocusRule(boolean enabled, int dailyLimitMinutes, boolean scheduleEnabled,
                     int startMinute, int endMinute, int weekdays) {
        if (dailyLimitMinutes < 0 || dailyLimitMinutes > 1440) {
            throw new IllegalArgumentException("Daily limit must be between 0 and 1440 minutes");
        }
        if (startMinute < 0 || startMinute >= 1440 || endMinute < 0 || endMinute >= 1440) {
            throw new IllegalArgumentException("Invalid schedule time");
        }
        if (weekdays < 0 || weekdays > 127 || scheduleEnabled && weekdays == 0) {
            throw new IllegalArgumentException("Select at least one weekday");
        }
        this.enabled = enabled;
        this.dailyLimitMinutes = dailyLimitMinutes;
        this.scheduleEnabled = scheduleEnabled;
        this.startMinute = startMinute;
        this.endMinute = endMinute;
        this.weekdays = weekdays;
    }

    public static FocusRule disabled() {
        return new FocusRule(false, 0, false, 22 * 60, 8 * 60, 127);
    }
}
