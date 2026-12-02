import org.telegram.messenger.focus.*;
import java.time.Instant;
import java.util.*;

public final class FocusScenarioTest {
    static int checks;
    static final TimeZone ZONE = TimeZone.getTimeZone("Europe/Moscow");
    static long at(String time) { return Instant.parse(time).toEpochMilli(); }
    static void yes(boolean actual) { checks++; if (!actual) throw new AssertionError("Scenario check " + checks); }
    static FocusScenario scenario(FocusScenario.Scope scope, boolean manual, boolean schedule, int from, int until, int days) {
        Map<Long,String> dialogs = new LinkedHashMap<>(); dialogs.put(42L, "Friend"); dialogs.put(-100L,"Channel");
        return new FocusScenario("test", "User-created", scope, true, manual, schedule, from, until, days, 0, dialogs);
    }
    public static void main(String[] args) {
        // Monday 23:00 Moscow and the following morning.
        long mon = at("2026-11-23T20:00:00Z"), tueMorning = at("2026-11-24T04:59:59Z"), tueEnd = at("2026-11-24T05:00:00Z");
        FocusScenario night = scenario(FocusScenario.Scope.ALL, false, true, 1320, 480, 1);
        yes(night.active(mon, ZONE)); yes(night.active(tueMorning, ZONE)); yes(!night.active(tueEnd, ZONE));
        yes(!night.active(at("2026-11-23T18:59:59Z"), ZONE)); yes(night.active(at("2026-11-23T19:00:00Z"), ZONE));
        yes(!night.active(at("2026-11-24T20:00:00Z"), ZONE));
        FocusScenario stopped = night.stop(mon, ZONE);
        yes(!stopped.active(mon + 1000, ZONE)); yes(!stopped.active(tueMorning, ZONE));
        yes(stopped.active(at("2026-11-30T20:00:00Z"), ZONE));
        yes(stopped.start().active(mon, ZONE));
        FocusScenario manual = scenario(FocusScenario.Scope.ALL, true, false, 0, 0, 0);
        yes(manual.active(mon, ZONE)); yes(manual.active(mon + 10 * 86400000L, ZONE)); yes(!manual.stop(mon, ZONE).active(mon, ZONE));
        FocusScenario combined = scenario(FocusScenario.Scope.ALL, true, true, 1320, 480, 1);
        yes(!combined.stop(mon, ZONE).active(tueMorning, ZONE));
        yes(combined.stop(tueEnd + 1000, ZONE).active(at("2026-11-30T20:00:00Z"), ZONE));
        FocusScenario full = scenario(FocusScenario.Scope.ALL, false, true, 0, 0, 127);
        yes(!full.stop(mon, ZONE).active(mon + 1000, ZONE)); yes(full.stop(mon, ZONE).active(at("2026-11-23T21:00:00Z"), ZONE));
        FocusScenario day = scenario(FocusScenario.Scope.ALL, false, true, 540, 1020, 1);
        yes(day.active(at("2026-11-23T06:00:00Z"), ZONE)); yes(!day.active(at("2026-11-23T14:00:00Z"), ZONE));
        yes(!day.stop(at("2026-11-23T07:00:00Z"), ZONE).active(at("2026-11-23T13:59:00Z"), ZONE));
        yes(manual.includes(42, false)); yes(manual.includes(-100, true)); yes(!manual.includes(0, false));
        FocusScenario channels = scenario(FocusScenario.Scope.CHANNELS, true, false, 0, 0, 0);
        yes(channels.includes(-100, true)); yes(!channels.includes(-101, false)); yes(!channels.includes(42, false));
        Map<Long,String> extras = new LinkedHashMap<>(); extras.put(42L, "Friend"); extras.put(-101L, "Group");
        FocusScenario mixed = new FocusScenario("mixed", "Channels and friends", FocusScenario.Scope.CHANNELS_AND_SELECTED,
                true, true, true, 1320, 480, 1, 0, extras);
        yes(mixed.includes(-100, true)); yes(mixed.includes(-999, true)); // A newly joined channel needs no selection.
        yes(mixed.includes(42, false)); yes(mixed.includes(-101, false));
        yes(!mixed.includes(43, false)); yes(!mixed.includes(-102, false)); yes(!mixed.includes(0, true));
        yes(mixed.active(mon, ZONE)); yes(!mixed.stop(mon, ZONE).active(mon + 1000, ZONE));
        yes(mixed.stop(mon, ZONE).start().includes(42, false));
        yes(mixed.stop(mon, ZONE).active(at("2026-11-30T20:00:00Z"), ZONE));
        FocusScenario onlyAutomatic = new FocusScenario("auto", "Channels", FocusScenario.Scope.CHANNELS_AND_SELECTED,
                true, true, false, 0, 0, 0, 0, Collections.emptyMap());
        yes(onlyAutomatic.includes(-100, true)); yes(!onlyAutomatic.includes(42, false));
        // Existing CHANNELS scenarios retain their old meaning even if an old draft kept selections.
        yes(!channels.includes(42, false));
        FocusScenario selected = scenario(FocusScenario.Scope.SELECTED, true, false, 0, 0, 0);
        yes(selected.includes(42, false)); yes(selected.includes(-100, true)); yes(!selected.includes(43, false));
        FocusScenario disabled = new FocusScenario("off", "Off", FocusScenario.Scope.ALL, false, true, false, 0, 0, 0, 0, Collections.emptyMap());
        yes(!disabled.active(mon, ZONE)); yes(disabled.start().active(mon, ZONE));
        try { new FocusScenario("bad", "", FocusScenario.Scope.ALL, true, false, false, 0, 0, 0, 0, Collections.emptyMap()); throw new AssertionError(); } catch (IllegalArgumentException expected) { checks++; }
        try { new FocusScenario("bad", "No selection", FocusScenario.Scope.SELECTED, true, false, false, 0, 0, 0, 0, Collections.emptyMap()); throw new AssertionError(); } catch (IllegalArgumentException expected) { checks++; }
        try { scenario(FocusScenario.Scope.ALL, false, true, 0, 0, 0); throw new AssertionError(); } catch (IllegalArgumentException expected) { checks++; }
        // DST fallback and spring forward: suppression ends at the local scheduled boundary.
        TimeZone berlin = TimeZone.getTimeZone("Europe/Berlin");
        FocusScenario weekend = scenario(FocusScenario.Scope.ALL, false, true, 1320, 480, 127);
        for (String date : new String[]{"2026-10-24T23:00:00Z", "2026-03-28T23:00:00Z"}) {
            long now = at(date); FocusScenario skip = weekend.stop(now, berlin);
            yes(!skip.active(now + 1000, berlin));
            Calendar c = Calendar.getInstance(berlin); c.setTimeInMillis(skip.suppressedUntil);
            yes(c.get(Calendar.HOUR_OF_DAY) == 8); yes(c.get(Calendar.MINUTE) == 0);
            yes(!weekend.active(skip.suppressedUntil, berlin));
            yes(weekend.active(skip.suppressedUntil + 15 * 3600000L, berlin));
        }
        System.out.println("PASS: " + checks + " scenario checks (manual, weekly, overnight, scopes, resume, DST)");
    }
}
