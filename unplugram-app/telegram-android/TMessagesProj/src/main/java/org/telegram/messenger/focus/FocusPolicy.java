package org.telegram.messenger.focus;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Pure Java policy: end boundaries are exclusive; overnight windows belong to their start day. */
public final class FocusPolicy {
    public enum Reason { NONE, SCHEDULE, DAILY_LIMIT, CHANNEL_BUDGET, SCENARIO }

    private FocusPolicy() { }

    public static Reason evaluate(FocusRule rule, long usedMillis, long now, TimeZone zone) {
        if (!rule.enabled) return Reason.NONE;
        if (rule.scheduleEnabled && inSchedule(rule, now, zone)) return Reason.SCHEDULE;
        if (rule.dailyLimitMinutes > 0 && usedMillis >= rule.dailyLimitMinutes * 60_000L) {
            return Reason.DAILY_LIMIT;
        }
        return Reason.NONE;
    }

    public static boolean inSchedule(FocusRule rule, long now, TimeZone zone) {
        Calendar date = Calendar.getInstance(zone);
        date.setTimeInMillis(now);
        int weekday = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int minute = date.get(Calendar.HOUR_OF_DAY) * 60 + date.get(Calendar.MINUTE);
        if (rule.startMinute == rule.endMinute) return selected(rule, weekday);
        if (rule.startMinute < rule.endMinute) {
            return selected(rule, weekday) && minute >= rule.startMinute && minute < rule.endMinute;
        }
        return minute >= rule.startMinute && selected(rule, weekday)
                || minute < rule.endMinute && selected(rule, (weekday + 6) % 7);
    }

    private static boolean selected(FocusRule rule, int weekday) {
        return (rule.weekdays & (1 << weekday)) != 0;
    }

    public static String dayKey(long now, TimeZone zone) {
        Calendar date = Calendar.getInstance(zone);
        date.setTimeInMillis(now);
        return String.format(Locale.US, "%04d-%02d-%02d", date.get(Calendar.YEAR),
                date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH));
    }

    public static long nextMidnight(long now, TimeZone zone) {
        Calendar date = Calendar.getInstance(zone);
        date.setTimeInMillis(now);
        date.add(Calendar.DAY_OF_MONTH, 1);
        date.set(Calendar.HOUR_OF_DAY, 0);
        date.set(Calendar.MINUTE, 0);
        date.set(Calendar.SECOND, 0);
        date.set(Calendar.MILLISECOND, 0);
        return date.getTimeInMillis();
    }
}
