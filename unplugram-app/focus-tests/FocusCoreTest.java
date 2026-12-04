import org.telegram.messenger.focus.FocusPolicy;
import org.telegram.messenger.focus.FocusRule;
import org.telegram.messenger.focus.FocusUsage;
import org.telegram.messenger.focus.FocusAccess;
import org.telegram.messenger.focus.FocusMessagePlan;
import org.telegram.messenger.focus.FocusPurpose;
import org.telegram.messenger.focus.FocusEntrySession;
import org.telegram.messenger.focus.FocusBudget;

import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** No Android SDK or test dependencies required. Runs the production Java policy and timer. */
public final class FocusCoreTest {
    private static final TimeZone MOSCOW = TimeZone.getTimeZone("Europe/Moscow");
    private static int checks;

    private static long at(String date) { return ZonedDateTime.parse(date).toInstant().toEpochMilli(); }
    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static FocusPolicy.Reason reason(FocusRule rule, long used, String date) {
        return FocusPolicy.evaluate(rule, used, at(date + "+03:00"), MOSCOW);
    }
    private static void invalid(Runnable action) {
        checks++;
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid input was accepted");
    }
    public static void main(String[] args) {
        FocusRule quota = new FocusRule(true, 15, false, 0, 0, 0);
        equal(FocusPolicy.Reason.NONE, reason(quota, 899_999, "2026-11-23T12:00:00"));
        equal(FocusPolicy.Reason.DAILY_LIMIT, reason(quota, 900_000, "2026-11-23T12:00:00"));
        equal(FocusPolicy.Reason.NONE, reason(FocusRule.disabled(), Long.MAX_VALUE, "2026-11-23T12:00:00"));
        FocusRule day = new FocusRule(true, 0, true, 9 * 60, 18 * 60, 31);
        equal(FocusPolicy.Reason.NONE, reason(day, 0, "2026-11-23T08:59:59"));
        equal(FocusPolicy.Reason.SCHEDULE, reason(day, 0, "2026-11-23T09:00:00"));
        equal(FocusPolicy.Reason.NONE, reason(day, 0, "2026-11-23T18:00:00"));
        equal(FocusPolicy.Reason.NONE, reason(day, 0, "2026-11-22T12:00:00"));
        FocusRule night = new FocusRule(true, 0, true, 22 * 60, 8 * 60, 1);
        equal(FocusPolicy.Reason.SCHEDULE, reason(night, 0, "2026-11-23T22:00:00"));
        equal(FocusPolicy.Reason.SCHEDULE, reason(night, 0, "2026-11-24T07:59:59"));
        equal(FocusPolicy.Reason.NONE, reason(night, 0, "2026-11-24T08:00:00"));
        equal(FocusPolicy.Reason.NONE, reason(night, 0, "2026-11-23T07:00:00"));
        equal(FocusPolicy.Reason.NONE, reason(night, 0, "2026-11-24T23:00:00"));
        FocusRule sundayNight = new FocusRule(true, 0, true, 23 * 60, 60, 64);
        equal(FocusPolicy.Reason.SCHEDULE, reason(sundayNight, 0, "2026-11-23T00:30:00"));
        FocusRule allDay = new FocusRule(true, 0, true, 0, 0, 1);
        equal(FocusPolicy.Reason.SCHEDULE, reason(allDay, 0, "2026-11-23T23:59:59"));
        equal(FocusPolicy.Reason.NONE, reason(allDay, 0, "2026-11-24T00:00:00"));
        FocusRule combined = new FocusRule(true, 1, true, 9 * 60, 18 * 60, 127);
        equal(FocusPolicy.Reason.SCHEDULE, reason(combined, 60_000, "2026-11-23T12:00:00"));
        equal(FocusPolicy.Reason.DAILY_LIMIT, reason(combined, 60_000, "2026-11-23T18:00:00"));
        invalid(() -> new FocusRule(true, -1, false, 0, 0, 0));
        invalid(() -> new FocusRule(true, 1441, false, 0, 0, 0));
        invalid(() -> new FocusRule(true, 0, true, 0, 0, 0));
        invalid(() -> new FocusRule(true, 0, true, 1440, 0, 1));
        invalid(() -> new FocusRule(true, 0, true, 0, 0, 128));

        Map<String, Long> totals = new HashMap<>();
        FocusUsage timer = new FocusUsage((key, value) -> totals.merge(key, value, Long::sum));
        long beforeMidnight = at("2026-11-23T23:59:59+03:00");
        timer.start(10_000, beforeMidnight);
        timer.start(10_500, beforeMidnight + 500); // Duplicate resume cannot lose time.
        timer.checkpoint(12_000, beforeMidnight + 2_000, MOSCOW);
        equal(1_000L, totals.get("2026-11-23"));
        equal(1_000L, totals.get("2026-11-24"));
        timer.stop(13_000, beforeMidnight + 3_000, MOSCOW);
        timer.checkpoint(100_000, beforeMidnight + 90_000, MOSCOW);
        equal(2_000L, totals.get("2026-11-24")); // Background must not count.
        timer.start(100_000, beforeMidnight + 90_000);
        timer.stop(101_000, beforeMidnight + 91_000 + 3_600_000, MOSCOW);
        equal(3_000L, totals.get("2026-11-24")); // Moving wall clock forward charges one second.
        timer.start(102_000, beforeMidnight + 91_000);
        timer.stop(103_000, beforeMidnight + 91_000 - 3_600_000, MOSCOW);
        equal(2_000L, totals.get("2026-11-23")); // Moving it backward still charges one second.
        equal("2026-11-24", FocusPolicy.dayKey(beforeMidnight + 1_000, MOSCOW));
        TimeZone berlin = TimeZone.getTimeZone("Europe/Berlin");
        long dstStart = at("2026-03-29T00:00:00+01:00");
        long dstEnd = at("2026-10-25T00:00:00+02:00");
        equal(23 * 3_600_000L, FocusPolicy.nextMidnight(dstStart, berlin) - dstStart);
        equal(25 * 3_600_000L, FocusPolicy.nextMidnight(dstEnd, berlin) - dstEnd);
        long noon = at("2026-11-23T12:00:00+03:00");
        FocusRule off = FocusRule.disabled();
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(true, false, true, 1, 59_999, off, 0, noon, MOSCOW));
        equal(FocusPolicy.Reason.CHANNEL_BUDGET, FocusAccess.evaluate(true, false, true, 1, 60_000, off, 0, noon, MOSCOW));
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(true, false, false, 1, 60_000, off, 0, noon, MOSCOW));
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(true, false, true, 0, Long.MAX_VALUE, off, 0, noon, MOSCOW));
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(false, false, true, 1, 60_000, combined, 60_000, noon, MOSCOW));
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(true, true, true, 1, 60_000, combined, 60_000, noon, MOSCOW));
        equal(FocusPolicy.Reason.SCHEDULE, FocusAccess.evaluate(true, false, true, 1, 60_000, combined, 60_000, noon, MOSCOW));
        equal(FocusPolicy.Reason.DAILY_LIMIT, FocusAccess.evaluate(true, false, false, 1, 60_000, quota, 900_000, noon, MOSCOW));
        equal(true, FocusAccess.temporaryActive(noon, 10_000, noon, 10_000));
        equal(true, FocusAccess.temporaryActive(noon, 10_000, noon + 299_999, 309_999));
        equal(false, FocusAccess.temporaryActive(noon, 10_000, noon + 300_000, 310_000));
        equal(false, FocusAccess.temporaryActive(noon, 10_000, noon + 1_000, 1_000)); // reboot/backwards monotonic clock
        equal(false, FocusAccess.temporaryActive(noon, 10_000, noon - 1, 10_001));
        equal(false, FocusAccess.temporaryActive(noon, 10_000, noon + 60_000, 10_001)); // changing wall clock cancels grace
        equal(false, FocusAccess.temporaryActive(0, -1, noon, 10_000));

        Map<String, Long> channels = new HashMap<>();
        FocusUsage firstChannel = new FocusUsage((dayKey, duration) -> channels.merge(dayKey, duration, Long::sum));
        FocusUsage secondChannel = new FocusUsage((dayKey, duration) -> channels.merge(dayKey, duration, Long::sum));
        firstChannel.start(0, noon);
        firstChannel.stop(35_000, noon + 35_000, MOSCOW);
        secondChannel.start(35_000, noon + 35_000);
        secondChannel.stop(60_000, noon + 60_000, MOSCOW);
        equal(60_000L, channels.get("2026-11-23"));
        equal(FocusPolicy.Reason.CHANNEL_BUDGET, FocusAccess.evaluate(true, false, true, 1,
                channels.get("2026-11-23"), off, 0, noon + 60_000, MOSCOW));
        equal(FocusPolicy.Reason.NONE, FocusAccess.evaluate(true, false, true, 1,
                channels.getOrDefault("2026-11-24", 0L), off, 0, noon + 86_400_000, MOSCOW));

        List<String> drafts = Arrays.asList(" Общий текст ", "Позвонить", "   ", "Общий текст");
        List<String> templates = FocusMessagePlan.templates(drafts);
        equal(Arrays.asList("Общий текст", "Позвонить"), templates);
        equal(" Общий текст ", drafts.get(0));
        equal(Arrays.asList("Для Саши", "Общий текст", "Позвонить"), FocusMessagePlan.forRecipient(templates, " Для Саши "));
        equal(Arrays.asList("Позвонить", "Общий текст"), FocusMessagePlan.forRecipient(templates, "Позвонить"));
        equal(templates, FocusMessagePlan.forRecipient(templates, "  "));
        equal(Arrays.asList("Общий текст", "Позвонить"), templates);
        equal(Collections.emptyList(), FocusMessagePlan.templates(Collections.singletonList(" ")));
        invalid(() -> FocusMessagePlan.templates(Collections.singletonList(new String(new char[2001]).replace('\0', 'x'))));
        equal(2000, FocusMessagePlan.checked(new String(new char[2000]).replace('\0', 'x')).length());
        invalid(() -> FocusMessagePlan.templates(Collections.nCopies(11, "текст")));
        equal("Ответить другу", FocusPurpose.checked(" \u00a0Ответить\n другу  "));
        equal(true, FocusPurpose.valid("ДЗ"));
        equal(true, FocusPurpose.valid("Check task #42"));
        equal(false, FocusPurpose.valid("\u00a0\t\n\u200b"));
        equal(false, FocusPurpose.valid("..."));
        equal(false, FocusPurpose.valid(null));
        equal(true, FocusPurpose.valid(new String(new char[200]).replace('\0', 'я')));
        equal(false, FocusPurpose.valid(new String(new char[201]).replace('\0', 'я')));
        FocusEntrySession visit = new FocusEntrySession();
        equal(true, visit.start(true));
        equal(true, visit.required());
        invalid(() -> visit.acknowledge(" "));
        equal(true, visit.required());
        visit.acknowledge("Ответить другу");
        equal(false, visit.required());
        equal(false, visit.start(true)); // another internal activity before the old one stops
        visit.stop(false);
        equal(false, visit.required());
        equal(false, visit.background());
        visit.stop(true); // rotation: preserve the acknowledgement
        equal(false, visit.start(true));
        equal(false, visit.required());
        visit.stop(false);
        equal(true, visit.background());
        equal(true, visit.start(true));
        equal(true, visit.required()); // a real foreground return must ask again
        visit.stop(true);
        equal(false, visit.start(true));
        equal(true, visit.required()); // rotating without answering must not bypass the question
        visit.stop(false);
        equal(true, visit.start(false));
        equal(false, visit.required()); // setting or master switch disabled
        visit.stop(false);
        equal(true, visit.start(true));
        equal(true, visit.required());
        FocusBudget allowance = FocusBudget.channels(1, 0);
        equal(100, allowance.percent);
        equal("01:00", FocusBudget.remainingClock(allowance.remainingMillis));
        equal(99, FocusBudget.channels(1, 1_000).percent);
        equal(50, FocusBudget.channels(1, 30_000).percent);
        equal(1, FocusBudget.channels(1, 59_999).percent);
        equal("00:01", FocusBudget.remainingClock(1));
        equal(0, FocusBudget.channels(1, 60_000).percent);
        equal(0L, FocusBudget.channels(1, 61_000).remainingMillis);
        equal(false, FocusBudget.channels(0, 60_000).limited());
        equal(100, FocusBudget.channels(1, -50).percent);
        equal("00:59", FocusBudget.usedClock(59_999));
        equal("1:00:00", FocusBudget.remainingClock(3_600_000));
        FocusRule own = new FocusRule(true, 10, false, 0, 0, 0);
        equal(FocusBudget.Scope.CHANNELS, FocusBudget.choose(own, 0, true, 1, 0).scope);
        equal(FocusBudget.Scope.CHAT, FocusBudget.choose(own, 599_000, true, 1, 0).scope);
        equal(FocusBudget.Scope.CHAT, FocusBudget.choose(own, 0, false, 1, 60_000).scope);
        equal(FocusBudget.Scope.NONE, FocusBudget.choose(FocusRule.disabled(), 0, false, 1, 60_000).scope);
        equal(FocusBudget.Scope.CHANNELS, FocusBudget.choose(FocusRule.disabled(), 0, true, 1, 60_000).scope);
        System.out.println("PASS: " + checks + " checks (budgets, percentages/seconds, foreground purpose, messages, lifecycle, clocks, DST)");
    }
}
