package org.telegram.messenger.focus;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;

import java.util.TimeZone;

/** Counts foreground time across client screens and accounts. Called on the main thread. */
public final class FocusAppUsage {
    public static final long MINUTE_MILLIS = 60_000L;
    private static FocusAppUsage instance;

    private final SharedPreferences preferences;
    private final FocusUsage session;
    private Activity foreground;
    private String storedDay;
    private long storedMillis;
    private final Runnable savePeriodically = new Runnable() {
        @Override public void run() {
            if (foreground == null) return;
            session.checkpoint(SystemClock.elapsedRealtime(), System.currentTimeMillis(), TimeZone.getDefault());
            AndroidUtilities.runOnUIThread(this, MINUTE_MILLIS);
        }
    };

    private FocusAppUsage(Context context) {
        preferences = context.getSharedPreferences("focus_app_usage", Context.MODE_PRIVATE);
        storedDay = preferences.getString("day", "");
        storedMillis = preferences.getLong("millis", 0);
        session = new FocusUsage((day, millis) -> {
            storedMillis = day.equals(storedDay) ? storedMillis + millis : millis;
            storedDay = day;
            preferences.edit().putString("day", storedDay).putLong("millis", storedMillis).apply();
        });
    }

    private static FocusAppUsage get() {
        if (instance == null) instance = new FocusAppUsage(ApplicationLoader.applicationContext);
        return instance;
    }

    public static void resume(Activity activity) {
        FocusAppUsage usage = get();
        if (usage.foreground == activity) return;
        usage.pauseForeground();
        usage.foreground = activity;
        usage.session.start(SystemClock.elapsedRealtime(), System.currentTimeMillis());
        AndroidUtilities.runOnUIThread(usage.savePeriodically, MINUTE_MILLIS);
    }

    public static void pause(Activity activity) {
        if (instance != null && instance.foreground == activity) instance.pauseForeground();
    }

    private void pauseForeground() {
        if (foreground == null) return;
        foreground = null;
        AndroidUtilities.cancelRunOnUIThread(savePeriodically);
        session.stop(SystemClock.elapsedRealtime(), System.currentTimeMillis(), TimeZone.getDefault());
    }

    public static long todayMillis() {
        FocusAppUsage usage = get();
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
        usage.session.checkpoint(SystemClock.elapsedRealtime(), now, zone);
        return FocusPolicy.dayKey(now, zone).equals(usage.storedDay) ? usage.storedMillis : 0;
    }
}
