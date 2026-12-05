package com.guard5g;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

final class History extends SQLiteOpenHelper {
    record Entry(long time, String title) {}
    private static final long RETENTION = 30L * 24 * 60 * 60 * 1000;
    private static History instance;
    static synchronized History get(Context context) {
        if (instance == null) instance = new History(context.getApplicationContext());
        return instance;
    }
    private History(Context context) { super(context, "history.db", null, 1); }
    public void onCreate(SQLiteDatabase db) { db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, title TEXT NOT NULL)"); }
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {}
    synchronized void add(String title) {
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("time", now);
        values.put("title", title);
        db.insertOrThrow("events", null, values);
        db.delete("events", "time < ?", new String[]{Long.toString(now - RETENTION)});
    }
    synchronized List<Entry> recent() {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("events", new String[]{"time", "title"}, "time >= ?",
                new String[]{Long.toString(System.currentTimeMillis() - RETENTION)}, null, null, "time DESC, id DESC", "200")) {
            while (rows.moveToNext()) items.add(new Entry(rows.getLong(0), rows.getString(1)));
        }
        return items;
    }
    synchronized void clear() { getWritableDatabase().delete("events", null, null); }
}
