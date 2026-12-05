package com.guard5g;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

final class History extends SQLiteOpenHelper {
    record Entry(long time, String title, Long end, String suppression) {}
    static final String[] V2 = {
            "ALTER TABLE events ADD COLUMN end_time INTEGER",
            "ALTER TABLE events ADD COLUMN suppression TEXT",
            "CREATE TABLE observations (start INTEGER PRIMARY KEY, end INTEGER NOT NULL, connection TEXT NOT NULL)",
            "CREATE TABLE observation_gaps (start INTEGER PRIMARY KEY, end INTEGER NOT NULL)"
    };
    private static final long RETENTION = 30L * 24 * 60 * 60 * 1000;
    private static History instance;
    static synchronized History get(Context context) {
        if (instance == null) instance = new History(context.getApplicationContext());
        return instance;
    }
    private History(Context context) { super(context, "history.db", null, 2); }
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, title TEXT NOT NULL)");
        onUpgrade(db, 1, 2);
    }
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) for (String statement : V2) db.execSQL(statement);
    }
    synchronized void add(String title) {
        add(System.currentTimeMillis(), title, null);
    }
    synchronized long add(long now, String title, String suppression) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("time", now);
        values.put("title", title);
        values.put("suppression", suppression);
        db.beginTransaction();
        try {
            long id = db.insertOrThrow("events", null, values);
            db.delete("events", "time < ?", new String[]{Long.toString(now - RETENTION)});
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }
    synchronized void closeIncident(long id, long end, String reason) {
        ContentValues values = new ContentValues();
        values.put("end_time", end);
        getWritableDatabase().update("events", values, "id=? AND time<=?", new String[]{Long.toString(id), Long.toString(end)});
        if (reason != null) getWritableDatabase().execSQL("UPDATE events SET suppression=COALESCE(suppression,?) WHERE id=?", new Object[]{reason, id});
    }
    synchronized void markSuppression(long id, String reason) {
        getWritableDatabase().execSQL("UPDATE events SET suppression=? WHERE id=?", new Object[]{reason, id});
    }

    synchronized void observe(long start, long end, String connection) {
        if (end <= start) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor last = db.rawQuery("SELECT start,end,connection FROM observations ORDER BY start DESC LIMIT 1", null)) {
                if (last.moveToFirst()) {
                    long lastEnd = last.getLong(1);
                    if (lastEnd == start && connection.equals(last.getString(2))) {
                        db.execSQL("UPDATE observations SET end=? WHERE start=?", new Object[]{end, last.getLong(0)});
                        db.setTransactionSuccessful();
                        return;
                    }
                    if (lastEnd < start) db.execSQL("INSERT OR IGNORE INTO observation_gaps VALUES (?,?)", new Object[]{lastEnd, start});
                }
            }
            db.execSQL("INSERT OR REPLACE INTO observations VALUES (?,?,?)", new Object[]{start, end, connection});
            db.delete("observations", "end < ?", new String[]{Long.toString(end - RETENTION)});
            db.delete("observation_gaps", "end < ?", new String[]{Long.toString(end - RETENTION)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    synchronized ActivityData.Summary summary(long from, long until) {
        List<ActivityData.Interval> intervals = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT start,end,connection FROM observations WHERE end>? AND start<? ORDER BY start",
                new String[]{Long.toString(from), Long.toString(until)})) {
            while (rows.moveToNext()) intervals.add(new ActivityData.Interval(rows.getLong(0), rows.getLong(1), rows.getString(2)));
        }
        return ActivityData.summarize(intervals, from, until);
    }
    synchronized List<Entry> recent() {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("events", new String[]{"time", "title", "end_time", "suppression"}, "time >= ?",
                new String[]{Long.toString(System.currentTimeMillis() - RETENTION)}, null, null, "time DESC, id DESC", "200")) {
            while (rows.moveToNext()) items.add(new Entry(rows.getLong(0), rows.getString(1), rows.isNull(2) ? null : rows.getLong(2), rows.getString(3)));
        }
        return items;
    }
    synchronized void clear() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("events", null, null);
            db.delete("observations", null, null);
            db.delete("observation_gaps", null, null);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
}
