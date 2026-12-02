package org.telegram.messenger.focus;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import java.io.OutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.TimeZone;

/** Private, account/user-isolated journal. Export reads a bounded database snapshot, not UI rows. */
public final class FocusHistory extends SQLiteOpenHelper {
    private static final java.util.Set<String> EXPORTS = new java.util.HashSet<>();
    private final String identity;
    private FocusHistory(Context context, int account, long userId) {
        super(context, "eclipse_goals_" + account + "_" + userId + ".db", null, 1);
        identity = "eclipse_goals_" + account + "_" + userId;
        setWriteAheadLoggingEnabled(true);
    }
    public static FocusHistory forAccount(int account) {
        return new FocusHistory(ApplicationLoader.applicationContext, account, UserConfig.getInstance(account).getClientUserId());
    }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE visits (id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, purpose TEXT NOT NULL, zone TEXT NOT NULL, utc_offset INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }
    public long add(String purpose) {
        String checked = FocusPurpose.checked(purpose);
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
        ContentValues values = new ContentValues();
        values.put("ts", now);
        values.put("purpose", checked);
        values.put("zone", zone.getID());
        values.put("utc_offset", zone.getOffset(now) / 60_000);
        return getWritableDatabase().insertOrThrow("visits", null, values);
    }
    public long count() {
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM visits", null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0;
        }
    }
    public long lastId() {
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT COALESCE(MAX(id),0) FROM visits", null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0;
        }
    }
    private static FocusVisit visit(Cursor c) {
        return new FocusVisit(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getInt(4));
    }
    public List<FocusVisit> recent() {
        List<FocusVisit> rows = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT id,ts,purpose,zone,utc_offset FROM visits ORDER BY id DESC LIMIT 100", null)) {
            while (cursor.moveToNext()) rows.add(visit(cursor));
        }
        return rows;
    }
    public void clearHistory() {
        synchronized (EXPORTS) {
            if (EXPORTS.contains(identity)) throw new IllegalStateException("Export in progress");
            getWritableDatabase().delete("visits", null, null);
        }
    }
    public void export(OutputStream output, long throughId) throws IOException {
        synchronized (EXPORTS) {
            if (!EXPORTS.add(identity)) throw new IOException("Export already in progress");
        }
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id,ts,purpose,zone,utc_offset FROM visits WHERE id<=? ORDER BY id ASC",
                new String[] {Long.toString(throughId)})) {
            Iterable<FocusVisit> records = () -> new Iterator<FocusVisit>() {
                boolean ready = cursor.moveToNext();
                @Override public boolean hasNext() { return ready; }
                @Override public FocusVisit next() {
                    if (!ready) throw new java.util.NoSuchElementException();
                    FocusVisit row = visit(cursor);
                    ready = cursor.moveToNext();
                    return row;
                }
            };
            FocusXlsx.write(output, records, cursor.getCount());
        } finally {
            synchronized (EXPORTS) { EXPORTS.remove(identity); }
        }
    }
}
