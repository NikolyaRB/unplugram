package org.telegram.messenger.focus;

import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;

/** User-created restriction; manual start and a weekly schedule may operate independently. */
public final class FocusScenario {
    public enum Scope { ALL, CHANNELS, SELECTED, CHANNELS_AND_SELECTED }
    public final String id, name;
    public final Scope scope;
    public final boolean enabled, manualActive, scheduleEnabled;
    public final int startMinute, endMinute, weekdays;
    public final long suppressedUntil;
    public final Map<Long, String> dialogs;
    private final FocusRule schedule;

    public FocusScenario(String id, String name, Scope scope, boolean enabled, boolean manualActive,
            boolean scheduleEnabled, int start, int end, int days, long suppressedUntil, Map<Long, String> dialogs) {
        if (id == null || id.isEmpty() || name == null || name.trim().isEmpty() || name.trim().length() > 60 || scope == null)
            throw new IllegalArgumentException("Name required (up to 60 characters)");
        if (dialogs == null || dialogs.size() > 500 || scope == Scope.SELECTED && dialogs.isEmpty())
            throw new IllegalArgumentException("Select at least one chat");
        this.schedule = new FocusRule(true, 0, scheduleEnabled, start, end, days);
        this.id = id; this.name = name.trim(); this.scope = scope;
        this.enabled = enabled; this.manualActive = manualActive; this.scheduleEnabled = scheduleEnabled;
        this.startMinute = start; this.endMinute = end; this.weekdays = days;
        this.suppressedUntil = Math.max(0, suppressedUntil);
        this.dialogs = Collections.unmodifiableMap(new LinkedHashMap<>(dialogs));
    }
    public boolean scheduled(long now, TimeZone zone) {
        return scheduleEnabled && FocusPolicy.inSchedule(schedule, now, zone);
    }
    public boolean active(long now, TimeZone zone) {
        return enabled && (manualActive || now >= suppressedUntil && scheduled(now, zone));
    }
    public boolean includes(long id, boolean channel) {
        return id != 0 && (scope == Scope.ALL
                || scope == Scope.CHANNELS && channel
                || scope == Scope.SELECTED && dialogs.containsKey(id)
                || scope == Scope.CHANNELS_AND_SELECTED && (channel || dialogs.containsKey(id)));
    }
    public FocusScenario start() { return copy(true, true, 0); }
    public FocusScenario stop(long now, TimeZone zone) {
        long until = 0;
        if (scheduled(now, zone)) {
            Calendar end = Calendar.getInstance(zone); end.setTimeInMillis(now);
            int minute = end.get(Calendar.HOUR_OF_DAY) * 60 + end.get(Calendar.MINUTE);
            if (startMinute == endMinute) {
                end.add(Calendar.DAY_OF_MONTH, 1); end.set(Calendar.HOUR_OF_DAY, 0); end.set(Calendar.MINUTE, 0);
            } else {
                if (startMinute > endMinute && minute >= startMinute) end.add(Calendar.DAY_OF_MONTH, 1);
                end.set(Calendar.HOUR_OF_DAY, endMinute / 60); end.set(Calendar.MINUTE, endMinute % 60);
            }
            end.set(Calendar.SECOND, 0); end.set(Calendar.MILLISECOND, 0);
            until = end.getTimeInMillis();
        }
        return copy(enabled, false, until);
    }
    private FocusScenario copy(boolean enabled, boolean manual, long until) {
        return new FocusScenario(id, name, scope, enabled, manual, scheduleEnabled, startMinute, endMinute, weekdays, until, dialogs);
    }
}
