package com.guard5g;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.guard5g.analytics.SignalAnalytics;
import java.util.ArrayList;
import java.util.List;

public final class History extends SQLiteOpenHelper {
    public static final int DATABASE_VERSION = 10;
    public record SimInfo(int subscriptionId, String label, long updatedAt) {}
    public record ClockState(long clockOffset, boolean needsReconcile) {}
    public record StorageStats(long dbBytes, int eventCount, int observationCount, int signalSampleCount, int speedTestCount) {}
    public record Entry(long time, String title, Long end, String suppression, String eventType,
                 String oldState, String newState, Integer subscription, String source, String incidentId,
                 long clockOffset, Integer sigRsrp, Integer sigRsrq, Integer sigSinr, String sigSource, Integer netValidated) {
        public Entry(long time, String title, Long end, String suppression, String eventType,
                     String oldState, String newState, Integer subscription, String source, String incidentId) {
            this(time, title, end, suppression, eventType, oldState, newState, subscription, source, incidentId,
                    0L, null, null, null, null, null);
        }
        public Entry(long time, String title, Long end, String suppression, String eventType,
                     String oldState, String newState, Integer subscription, String source, String incidentId, long clockOffset) {
            this(time, title, end, suppression, eventType, oldState, newState, subscription, source, incidentId,
                    clockOffset, null, null, null, null, null);
        }
    }
    public record SpeedTestEntry(long id, long time, String provider, String serverName, String serverUrl,
                          String connectionType, String carrier, String mode,
                          double downloadMbps, double uploadMbps, double latencyMs, double jitterMs,
                          long bytesTransferred, long durationMs, String notes) {
        public SpeedTestEntry(long id, long time, String provider, String serverName, String serverUrl,
                              String connectionType, String carrier, String mode,
                              double downloadMbps, double uploadMbps, double latencyMs, double jitterMs,
                              long bytesTransferred, long durationMs) {
            this(id, time, provider, serverName, serverUrl, connectionType, carrier, mode,
                    downloadMbps, uploadMbps, latencyMs, jitterMs, bytesTransferred, durationMs, null);
        }
    }
    static final String[] V2 = {
            "ALTER TABLE events ADD COLUMN end_time INTEGER",
            "ALTER TABLE events ADD COLUMN suppression TEXT",
            "CREATE TABLE observations (start INTEGER PRIMARY KEY, end INTEGER NOT NULL, connection TEXT NOT NULL)",
            "CREATE TABLE observation_gaps (start INTEGER PRIMARY KEY, end INTEGER NOT NULL)"
    };
    static final String[] V3 = {
            "ALTER TABLE events ADD COLUMN event_type TEXT",
            "ALTER TABLE events ADD COLUMN old_state TEXT",
            "ALTER TABLE events ADD COLUMN new_state TEXT",
            "ALTER TABLE events ADD COLUMN subscription_id INTEGER",
            "UPDATE events SET event_type='legacy' WHERE event_type IS NULL"
    };
    static final String[] V4 = {
            "ALTER TABLE events ADD COLUMN source TEXT",
            "ALTER TABLE events ADD COLUMN incident_id TEXT"
    };
    static final String[] V5 = {
            "CREATE INDEX observations_end_idx ON observations(end)"
    };
    static final String[] V6 = {
            "ALTER TABLE observations ADD COLUMN clock_offset INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE observation_gaps ADD COLUMN clock_offset INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE events ADD COLUMN clock_offset INTEGER NOT NULL DEFAULT 0"
    };
    static final String[] V7 = {
            "CREATE TABLE clock_state (id INTEGER PRIMARY KEY CHECK (id=1), clock_offset INTEGER NOT NULL, needs_reconcile INTEGER NOT NULL)",
            "INSERT INTO clock_state (id,clock_offset,needs_reconcile) VALUES (1,COALESCE((SELECT clock_offset FROM (SELECT clock_offset,end AS timeline_position,1 AS priority,start AS tie_breaker FROM observations UNION ALL SELECT clock_offset,end AS timeline_position,0 AS priority,start AS tie_breaker FROM observation_gaps UNION ALL SELECT clock_offset,time+clock_offset AS timeline_position,2 AS priority,id AS tie_breaker FROM events WHERE event_type='clock_adjustment') ORDER BY timeline_position DESC,priority DESC,tie_breaker DESC LIMIT 1),0),1)"
    };
    static final String[] V8 = {
            "CREATE TABLE speed_tests (id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER NOT NULL, provider TEXT NOT NULL, server_name TEXT NOT NULL, server_url TEXT NOT NULL, connection_type TEXT NOT NULL, carrier TEXT, mode TEXT NOT NULL, download_mbps REAL NOT NULL, upload_mbps REAL NOT NULL, latency_ms REAL NOT NULL, jitter_ms REAL NOT NULL, bytes_transferred INTEGER NOT NULL, duration_ms INTEGER NOT NULL)",
            "CREATE INDEX speed_tests_time_idx ON speed_tests(time)"
    };
    static final String[] V9 = {
            "ALTER TABLE observations ADD COLUMN subscription_id INTEGER",
            "CREATE TABLE sim_labels (subscription_id INTEGER PRIMARY KEY, label TEXT NOT NULL, updated_at INTEGER NOT NULL)"
    };
    static final String[] V10 = {
            "CREATE TABLE signal_samples (time INTEGER NOT NULL, tech TEXT NOT NULL, source TEXT NOT NULL, rsrp INTEGER NOT NULL, rsrq INTEGER NOT NULL, sinr INTEGER NOT NULL, level INTEGER NOT NULL, clock_offset INTEGER NOT NULL DEFAULT 0, subscription_id INTEGER)",
            "CREATE INDEX signal_samples_time_idx ON signal_samples(time)",
            "ALTER TABLE speed_tests ADD COLUMN notes TEXT",
            "ALTER TABLE events ADD COLUMN sig_rsrp INTEGER",
            "ALTER TABLE events ADD COLUMN sig_rsrq INTEGER",
            "ALTER TABLE events ADD COLUMN sig_sinr INTEGER",
            "ALTER TABLE events ADD COLUMN sig_source TEXT",
            "ALTER TABLE events ADD COLUMN net_validated INTEGER"
    };
    private static final long DEFAULT_RETENTION_MS = 30L * 24 * 60 * 60 * 1000;
    private volatile long retentionMs = DEFAULT_RETENTION_MS;
    private static History instance;
    public static synchronized History get(Context context) {
        if (instance == null) instance = new History(context.getApplicationContext());
        return instance;
    }
    private History(Context context) {
        super(context, "history.db", null, DATABASE_VERSION, db -> {
            try {
                java.io.File src = new java.io.File(db.getPath());
                if (src.isFile()) {
                    long ts = System.currentTimeMillis();
                    java.io.File bak = new java.io.File(src.getParentFile(), "history.db.corrupt." + ts);
                    java.nio.file.Files.copy(src.toPath(), bak.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    for (String suffix : new String[]{"-wal", "-shm"}) {
                        java.io.File aux = new java.io.File(src.getPath() + suffix);
                        if (aux.isFile()) {
                            java.nio.file.Files.copy(aux.toPath(),
                                    new java.io.File(bak.getPath() + suffix).toPath(),
                                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                    com.guard5g.preferences.GuardPrefs.get(context).edit()
                            .putBoolean("dbCorruptionRecovered", true).apply();
                }
            } catch (java.io.IOException | RuntimeException ignored) { }
            new android.database.DefaultDatabaseErrorHandler().onCorruption(db);
        });
        int days = com.guard5g.preferences.GuardPrefs.get(context)
                .getInt(com.guard5g.preferences.GuardPrefs.KEY_RETENTION_DAYS,
                        com.guard5g.preferences.GuardPrefs.DEFAULT_RETENTION_DAYS);
        retentionMs = com.guard5g.preferences.GuardPrefs.retentionMillis(days);
    }

    public synchronized void setRetentionDays(int days) {
        retentionMs = com.guard5g.preferences.GuardPrefs.retentionMillis(days);
    }

    public synchronized void pruneNow(long nowWall) {
        if (retentionMs == Long.MAX_VALUE) return;
        long cutoff = nowWall - retentionMs;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("events", "time < ?", new String[]{Long.toString(cutoff)});
            db.delete("observations", "end < ?", new String[]{Long.toString(cutoff)});
            db.delete("observation_gaps", "end < ?", new String[]{Long.toString(cutoff)});
            db.delete("speed_tests", "time < ?", new String[]{Long.toString(cutoff)});
            db.delete("signal_samples", "time < ?", new String[]{Long.toString(cutoff)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, title TEXT NOT NULL)");
        for (String statement : migrations(1, DATABASE_VERSION)) db.execSQL(statement);
    }
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        for (String statement : migrations(oldVersion, newVersion)) db.execSQL(statement);
    }
    static List<String> migrations(int oldVersion, int newVersion) {
        List<String> statements = new ArrayList<>();
        if (oldVersion < 2 && newVersion >= 2) for (String statement : V2) statements.add(statement);
        if (oldVersion < 3 && newVersion >= 3) for (String statement : V3) statements.add(statement);
        if (oldVersion < 4 && newVersion >= 4) for (String statement : V4) statements.add(statement);
        if (oldVersion < 5 && newVersion >= 5) for (String statement : V5) statements.add(statement);
        if (oldVersion < 6 && newVersion >= 6) for (String statement : V6) statements.add(statement);
        if (oldVersion < 7 && newVersion >= 7) for (String statement : V7) statements.add(statement);
        if (oldVersion < 8 && newVersion >= 8) for (String statement : V8) statements.add(statement);
        if (oldVersion < 9 && newVersion >= 9) for (String statement : V9) statements.add(statement);
        if (oldVersion < 10 && newVersion >= 10) for (String statement : V10) statements.add(statement);
        return statements;
    }
    synchronized void add(String title) {
        add(System.currentTimeMillis(), title, null);
    }
    synchronized long add(long now, String title, String suppression) {
        return add(now, title, suppression, "user_action", null, null, null, "app", null);
    }

    synchronized long transition(long now, String from, String to, Integer subscription, String source, String incidentId) {
        return add(now, from + " -> " + to, null, "radio_transition", from, to, subscription, source, incidentId);
    }

    synchronized long add(long now, String title, String suppression, String eventType,
                          String oldState, String newState, Integer subscription) {
        return add(now, title, suppression, eventType, oldState, newState, subscription, "app", null);
    }

    synchronized long add(long now, String title, String suppression, String eventType,
                          String oldState, String newState, Integer subscription, String source, String incidentId) {
        return add(now, title, suppression, eventType, oldState, newState, subscription, source, incidentId, 0,
                null, null, null, null, null);
    }

    synchronized long addWithContext(long now, String title, String suppression, String eventType,
                                     String oldState, String newState, Integer subscription, String source,
                                     String incidentId, Integer sigRsrp, Integer sigRsrq, Integer sigSinr,
                                     String sigSource, Integer netValidated) {
        return add(now, title, suppression, eventType, oldState, newState, subscription, source, incidentId, 0,
                sigRsrp, sigRsrq, sigSinr, sigSource, netValidated);
    }

    synchronized long clockAdjustment(long now, long offset, String oldState, String newState,
                                      Integer subscription, String incidentId) {
        return add(now, "System clock changed; connection-time timestamps may be shifted", null,
                "clock_adjustment", oldState, newState, subscription, "observation_clock", incidentId, offset,
                null, null, null, null, null);
    }

    private synchronized long add(long now, String title, String suppression, String eventType,
                                 String oldState, String newState, Integer subscription, String source,
                                 String incidentId, long clockOffset,
                                 Integer sigRsrp, Integer sigRsrq, Integer sigSinr, String sigSource, Integer netValidated) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("time", now);
        values.put("title", title);
        values.put("suppression", suppression);
        values.put("event_type", eventType);
        values.put("old_state", oldState);
        values.put("new_state", newState);
        if (subscription == null) values.putNull("subscription_id");
        else values.put("subscription_id", subscription);
        values.put("source", source);
        values.put("incident_id", incidentId);
        values.put("clock_offset", clockOffset);
        if (sigRsrp == null) values.putNull("sig_rsrp"); else values.put("sig_rsrp", sigRsrp);
        if (sigRsrq == null) values.putNull("sig_rsrq"); else values.put("sig_rsrq", sigRsrq);
        if (sigSinr == null) values.putNull("sig_sinr"); else values.put("sig_sinr", sigSinr);
        if (sigSource == null) values.putNull("sig_source"); else values.put("sig_source", sigSource);
        if (netValidated == null) values.putNull("net_validated"); else values.put("net_validated", netValidated);
        db.beginTransaction();
        try {
            long id = db.insertOrThrow("events", null, values);
            if ("clock_adjustment".equals(eventType)) {
                db.execSQL("UPDATE clock_state SET clock_offset=?,needs_reconcile=0 WHERE id=1", new Object[]{clockOffset});
            }
            if (retentionMs != Long.MAX_VALUE) {
                db.delete("events", "time < ?", new String[]{Long.toString(now - retentionMs)});
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }
    synchronized long latestClockOffset(Long fallback) {
        SQLiteDatabase db = getWritableDatabase();
        long storedOffset;
        boolean needsReconcile;
        try (Cursor rows = db.rawQuery(
                "SELECT clock_offset,needs_reconcile FROM clock_state WHERE id=1", null)) {
            if (!rows.moveToFirst()) return fallback == null ? 0 : fallback;
            storedOffset = rows.getLong(0);
            needsReconcile = rows.getInt(1) != 0;
        }
        boolean hasHistory = needsReconcile && hasClockHistory(db);
        long restoredOffset = restoreClockOffset(storedOffset, needsReconcile, hasHistory, fallback);
        if (needsReconcile) {
            db.execSQL("UPDATE clock_state SET clock_offset=?,needs_reconcile=0 WHERE id=1",
                    new Object[]{restoredOffset});
        }
        return restoredOffset;
    }
    private static boolean hasClockHistory(SQLiteDatabase db) {
        try (Cursor rows = db.rawQuery(
                "SELECT EXISTS(SELECT 1 FROM events WHERE event_type='clock_adjustment') OR EXISTS(SELECT 1 FROM observations WHERE clock_offset<>0) OR EXISTS(SELECT 1 FROM observation_gaps WHERE clock_offset<>0)",
                null)) {
            return rows.moveToFirst() && rows.getInt(0) != 0;
        }
    }
    static long restoreClockOffset(long storedOffset, boolean needsReconcile, boolean hasClockHistory, Long fallback) {
        return needsReconcile && !hasClockHistory && fallback != null ? fallback : storedOffset;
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

    public synchronized void upsertSimLabel(int subscriptionId, String label, long updatedAt) {
        if (subscriptionId < 0 || label == null || label.isBlank()) return;
        getWritableDatabase().execSQL(
                "INSERT OR REPLACE INTO sim_labels (subscription_id,label,updated_at) VALUES (?,?,?)",
                new Object[]{subscriptionId, label, updatedAt});
    }

    public synchronized List<SimInfo> knownSims() {
        List<SimInfo> sims = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT subscription_id,label,updated_at FROM sim_labels ORDER BY updated_at DESC", null)) {
            while (rows.moveToNext()) sims.add(new SimInfo(rows.getInt(0), rows.getString(1), rows.getLong(2)));
        }
        return sims;
    }

    synchronized void observe(long start, long end, String connection) {
        observe(start, end, connection, 0, true, null);
    }
    synchronized void observe(long start, long end, String connection, boolean recordGap) {
        observe(start, end, connection, 0, recordGap, null);
    }
    synchronized void observe(long start, long end, String connection, long clockOffset, boolean recordGap) {
        observe(start, end, connection, clockOffset, recordGap, null);
    }
    synchronized void observe(long start, long end, String connection, long clockOffset, boolean recordGap, Integer subscriptionId) {
        if (end <= start) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor last = db.rawQuery("SELECT start,end,connection,clock_offset,subscription_id FROM observations ORDER BY end DESC LIMIT 1", null)) {
                if (last.moveToFirst()) {
                    long lastEnd = last.getLong(1);
                    ActivityData.Interval interval = ActivityData.nonOverlappingInterval(start, end, connection, lastEnd);
                    if (interval == null) {
                        db.setTransactionSuccessful();
                        return;
                    }
                    start = interval.start();
                    end = interval.end();
                    Integer lastSub = last.isNull(4) ? null : last.getInt(4);
                    boolean sameSub = java.util.Objects.equals(lastSub, subscriptionId);
                    if (lastEnd == start && connection.equals(last.getString(2)) && clockOffset == last.getLong(3) && sameSub) {
                        db.execSQL("UPDATE observations SET end=? WHERE start=?", new Object[]{end, last.getLong(0)});
                        db.setTransactionSuccessful();
                        return;
                    }
                    if (recordGap && lastEnd < start) {
                        db.execSQL("INSERT OR IGNORE INTO observation_gaps (start,end,clock_offset) VALUES (?,?,?)",
                                new Object[]{lastEnd, start, clockOffset});
                    }
                }
            }
            ContentValues cv = new ContentValues();
            cv.put("start", start);
            cv.put("end", end);
            cv.put("connection", connection);
            cv.put("clock_offset", clockOffset);
            if (subscriptionId == null || subscriptionId < 0) cv.putNull("subscription_id");
            else cv.put("subscription_id", subscriptionId);
            db.insertWithOnConflict("observations", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            if (retentionMs != Long.MAX_VALUE) {
                db.delete("observations", "end < ?", new String[]{Long.toString(end - retentionMs)});
                db.delete("observation_gaps", "end < ?", new String[]{Long.toString(end - retentionMs)});
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public synchronized List<ActivityData.Interval> observations(long from, long until) {
        return observations(from, until, null);
    }

    public synchronized List<ActivityData.Interval> observations(long from, long until, Integer subscriptionFilter) {
        List<ActivityData.Interval> intervals = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        long minimumOffset = 0, maximumOffset = 0;
        try (Cursor offsets = db.rawQuery("SELECT MIN(clock_offset),MAX(clock_offset) FROM observations", null)) {
            if (offsets.moveToFirst() && !offsets.isNull(0)) {
                minimumOffset = offsets.getLong(0);
                maximumOffset = offsets.getLong(1);
            }
        }
        String sql = subscriptionFilter == null
                ? "SELECT start,end,connection,clock_offset FROM observations WHERE end>? AND start<? ORDER BY start"
                : "SELECT start,end,connection,clock_offset FROM observations WHERE end>? AND start<? AND subscription_id=? ORDER BY start";
        String[] args = subscriptionFilter == null
                ? new String[]{Long.toString(from + minimumOffset), Long.toString(until + maximumOffset)}
                : new String[]{Long.toString(from + minimumOffset), Long.toString(until + maximumOffset), Integer.toString(subscriptionFilter)};
        try (Cursor rows = db.rawQuery(sql, args)) {
            while (rows.moveToNext()) intervals.add(ActivityData.observationInterval(
                    rows.getLong(0), rows.getLong(1), rows.getLong(3), rows.getString(2)));
        }
        return intervals;
    }

    public synchronized ActivityData.Summary summary(long from, long until) {
        return summary(from, until, null);
    }

    public synchronized ActivityData.Summary summary(long from, long until, Integer subscriptionFilter) {
        return summarizeWindow(from, until, subscriptionFilter, observations(from, until, subscriptionFilter));
    }

    synchronized ActivityData.Summary summarizeWindow(long from, long until, Integer subscriptionFilter,
                                                       List<ActivityData.Interval> intervals) {
        SQLiteDatabase db = getReadableDatabase();
        List<ActivityData.Gap> gaps = new ArrayList<>();
        if (subscriptionFilter == null) {
            long minOff = 0L, maxOff = 0L;
            try (Cursor offsets = db.rawQuery("SELECT MIN(clock_offset),MAX(clock_offset) FROM observation_gaps", null)) {
                if (offsets.moveToFirst() && !offsets.isNull(0)) {
                    minOff = offsets.getLong(0);
                    maxOff = offsets.getLong(1);
                }
            }
            try (Cursor rows = db.rawQuery(
                    "SELECT start,end,clock_offset FROM observation_gaps WHERE end>? AND start<? ORDER BY start",
                    new String[]{Long.toString(from + minOff), Long.toString(until + maxOff)})) {
                while (rows.moveToNext()) gaps.add(new ActivityData.Gap(rows.getLong(0), rows.getLong(1), rows.getLong(2)));
            }
        }
        return ActivityData.summarize(intervals, gaps, from, until);
    }
    public synchronized List<Entry> recent() {
        return recent(Long.MIN_VALUE, Long.MAX_VALUE);
    }

    public synchronized List<Entry> recent(long fromInclusive, long untilExclusive) {
        return readWindow(fromInclusive, untilExclusive, "200");
    }

    // The UI pagination cap must not truncate counts in the selected time window.
    synchronized List<Entry> analyticsEvents(long fromInclusive, long untilExclusive) {
        return readWindow(fromInclusive, untilExclusive, null);
    }

    private List<Entry> readWindow(long fromInclusive, long untilExclusive, String limit) {
        List<Entry> items = new ArrayList<>();
        long cutoff = retentionMs == Long.MAX_VALUE ? fromInclusive
                : Math.max(fromInclusive, System.currentTimeMillis() - retentionMs);
        String selection = "time >= ? AND time < ?";
        String[] args = {Long.toString(cutoff), Long.toString(untilExclusive)};
        try (Cursor rows = getReadableDatabase().query("events",
                new String[]{"time", "title", "end_time", "suppression", "event_type", "old_state", "new_state",
                        "subscription_id", "source", "incident_id", "clock_offset",
                        "sig_rsrp", "sig_rsrq", "sig_sinr", "sig_source", "net_validated"},
                selection, args, null, null, "time DESC, id DESC", limit)) {
            while (rows.moveToNext()) items.add(new Entry(rows.getLong(0), rows.getString(1),
                    rows.isNull(2) ? null : rows.getLong(2), rows.getString(3), rows.getString(4),
                    rows.getString(5), rows.getString(6), rows.isNull(7) ? null : rows.getInt(7),
                    rows.getString(8), rows.getString(9), rows.getLong(10),
                    rows.isNull(11) ? null : rows.getInt(11),
                    rows.isNull(12) ? null : rows.getInt(12),
                    rows.isNull(13) ? null : rows.getInt(13),
                    rows.getString(14),
                    rows.isNull(15) ? null : rows.getInt(15)));
        }
        return items;
    }

    public synchronized List<Entry> allEventsForBackup() {
        List<Entry> items = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("events",
                new String[]{"time", "title", "end_time", "suppression", "event_type", "old_state", "new_state",
                        "subscription_id", "source", "incident_id", "clock_offset",
                        "sig_rsrp", "sig_rsrq", "sig_sinr", "sig_source", "net_validated"},
                null, null, null, null, "time ASC, id ASC")) {
            while (rows.moveToNext()) items.add(new Entry(rows.getLong(0), rows.getString(1),
                    rows.isNull(2) ? null : rows.getLong(2), rows.getString(3), rows.getString(4),
                    rows.getString(5), rows.getString(6), rows.isNull(7) ? null : rows.getInt(7),
                    rows.getString(8), rows.getString(9), rows.getLong(10),
                    rows.isNull(11) ? null : rows.getInt(11),
                    rows.isNull(12) ? null : rows.getInt(12),
                    rows.isNull(13) ? null : rows.getInt(13),
                    rows.getString(14),
                    rows.isNull(15) ? null : rows.getInt(15)));
        }
        return items;
    }

    public synchronized List<ActivityData.Interval> allObservationsForBackup() {
        List<ActivityData.Interval> intervals = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT start,end,connection,clock_offset,subscription_id FROM observations ORDER BY start", null)) {
            while (rows.moveToNext()) {
                Integer sub = rows.isNull(4) ? null : rows.getInt(4);
                intervals.add(ActivityData.observationInterval(
                        rows.getLong(0), rows.getLong(1), rows.getLong(3), rows.getString(2), sub));
            }
        }
        return intervals;
    }

    public synchronized ClockState clockStateForBackup() {
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT clock_offset,needs_reconcile FROM clock_state WHERE id=1", null)) {
            if (rows.moveToFirst()) return new ClockState(rows.getLong(0), rows.getInt(1) != 0);
        }
        return new ClockState(0L, false);
    }

    public synchronized List<SpeedTestEntry> allSpeedTestsForBackup() {
        List<SpeedTestEntry> list = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("speed_tests",
                new String[]{"id", "time", "provider", "server_name", "server_url", "connection_type",
                        "carrier", "mode", "download_mbps", "upload_mbps", "latency_ms", "jitter_ms",
                        "bytes_transferred", "duration_ms", "notes"},
                null, null, null, null, "time ASC, id ASC")) {
            while (rows.moveToNext()) {
                list.add(new SpeedTestEntry(
                        rows.getLong(0), rows.getLong(1), rows.getString(2), rows.getString(3),
                        rows.getString(4), rows.getString(5), rows.getString(6), rows.getString(7),
                        rows.getDouble(8), rows.getDouble(9), rows.getDouble(10), rows.getDouble(11),
                        rows.getLong(12), rows.getLong(13), rows.getString(14)));
            }
        }
        return list;
    }

    public synchronized List<SignalAnalytics.Sample> allSignalSamplesForBackup() {
        List<SignalAnalytics.Sample> samples = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT time,tech,source,rsrp,rsrq,sinr,level,clock_offset,subscription_id FROM signal_samples ORDER BY time ASC",
                null)) {
            while (rows.moveToNext()) {
                Integer sub = rows.isNull(8) ? null : rows.getInt(8);
                samples.add(new SignalAnalytics.Sample(
                        rows.getLong(0), rows.getString(1), rows.getString(2),
                        rows.getInt(3), rows.getInt(4), rows.getInt(5), rows.getInt(6),
                        rows.getLong(7), sub));
            }
        }
        return samples;
    }

    public synchronized List<ActivityData.Gap> allGapsForBackup() {
        List<ActivityData.Gap> gaps = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT start,end,clock_offset FROM observation_gaps ORDER BY start", null)) {
            while (rows.moveToNext()) gaps.add(new ActivityData.Gap(rows.getLong(0), rows.getLong(1), rows.getLong(2)));
        }
        return gaps;
    }

    public synchronized void restore(List<Entry> events, List<ActivityData.Interval> intervals,
                                     List<ActivityData.Gap> gaps, boolean replace) {
        restoreFull(events, intervals, gaps, List.of(), List.of(), null, replace);
    }

    public synchronized void restoreFull(List<Entry> events, List<ActivityData.Interval> intervals,
                                         List<ActivityData.Gap> gaps, List<SpeedTestEntry> speedTests,
                                         List<SimInfo> simLabels, ClockState clockState, boolean replace) {
        restoreFullV3(events, intervals, gaps, speedTests, simLabels, List.of(), clockState, replace);
    }

    public synchronized void restoreFullV3(List<Entry> events, List<ActivityData.Interval> intervals,
                                           List<ActivityData.Gap> gaps, List<SpeedTestEntry> speedTests,
                                           List<SimInfo> simLabels, List<SignalAnalytics.Sample> signalSamples,
                                           ClockState clockState, boolean replace) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (replace) {
                db.delete("events", null, null);
                db.delete("observations", null, null);
                db.delete("observation_gaps", null, null);
                db.delete("speed_tests", null, null);
                db.delete("sim_labels", null, null);
                db.delete("signal_samples", null, null);
            }
            for (Entry e : events) {
                if (!replace) {
                    try (Cursor dup = db.rawQuery("SELECT 1 FROM events WHERE time=? AND title=? LIMIT 1",
                            new String[]{Long.toString(e.time()), e.title()})) {
                        if (dup.moveToFirst()) continue;
                    }
                }
                ContentValues v = new ContentValues();
                v.put("time", e.time());
                v.put("title", e.title());
                if (e.end() == null) v.putNull("end_time"); else v.put("end_time", e.end());
                v.put("suppression", e.suppression());
                v.put("event_type", e.eventType());
                v.put("old_state", e.oldState());
                v.put("new_state", e.newState());
                if (e.subscription() == null) v.putNull("subscription_id"); else v.put("subscription_id", e.subscription());
                v.put("source", e.source());
                v.put("incident_id", e.incidentId());
                v.put("clock_offset", e.clockOffset());
                if (e.sigRsrp() == null) v.putNull("sig_rsrp"); else v.put("sig_rsrp", e.sigRsrp());
                if (e.sigRsrq() == null) v.putNull("sig_rsrq"); else v.put("sig_rsrq", e.sigRsrq());
                if (e.sigSinr() == null) v.putNull("sig_sinr"); else v.put("sig_sinr", e.sigSinr());
                if (e.sigSource() == null) v.putNull("sig_source"); else v.put("sig_source", e.sigSource());
                if (e.netValidated() == null) v.putNull("net_validated"); else v.put("net_validated", e.netValidated());
                db.insertOrThrow("events", null, v);
            }
            for (ActivityData.Interval iv : intervals) {
                ContentValues cv = new ContentValues();
                cv.put("start", iv.start());
                cv.put("end", iv.end());
                cv.put("connection", iv.connection());
                cv.put("clock_offset", iv.clockOffset());
                if (iv.subscriptionId() == null) cv.putNull("subscription_id");
                else cv.put("subscription_id", iv.subscriptionId());
                db.insertWithOnConflict("observations", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            }
            for (ActivityData.Gap g : gaps) {
                db.execSQL("INSERT OR IGNORE INTO observation_gaps (start,end,clock_offset) VALUES (?,?,?)",
                        new Object[]{g.start(), g.end(), g.clockOffset()});
            }
            if (speedTests != null) {
                for (SpeedTestEntry st : speedTests) {
                    if (!replace) {
                        try (Cursor dup = db.rawQuery("SELECT 1 FROM speed_tests WHERE time=? AND server_url=? LIMIT 1",
                                new String[]{Long.toString(st.time()), st.serverUrl()})) {
                            if (dup.moveToFirst()) continue;
                        }
                    }
                    ContentValues sv = new ContentValues();
                    sv.put("time", st.time());
                    sv.put("provider", st.provider());
                    sv.put("server_name", st.serverName());
                    sv.put("server_url", st.serverUrl());
                    sv.put("connection_type", st.connectionType());
                    sv.put("carrier", st.carrier());
                    sv.put("mode", st.mode());
                    sv.put("download_mbps", st.downloadMbps());
                    sv.put("upload_mbps", st.uploadMbps());
                    sv.put("latency_ms", st.latencyMs());
                    sv.put("jitter_ms", st.jitterMs());
                    sv.put("bytes_transferred", st.bytesTransferred());
                    sv.put("duration_ms", st.durationMs());
                    if (st.notes() == null) sv.putNull("notes"); else sv.put("notes", st.notes());
                    db.insertOrThrow("speed_tests", null, sv);
                }
            }
            if (simLabels != null) {
                for (SimInfo sim : simLabels) {
                    if (sim.subscriptionId() < 0 || sim.label() == null || sim.label().isBlank()) continue;
                    db.execSQL("INSERT OR REPLACE INTO sim_labels (subscription_id,label,updated_at) VALUES (?,?,?)",
                            new Object[]{sim.subscriptionId(), sim.label(), sim.updatedAt()});
                }
            }
            if (signalSamples != null) {
                for (SignalAnalytics.Sample s : signalSamples) {
                    if (!replace) {
                        try (Cursor dup = db.rawQuery("SELECT 1 FROM signal_samples WHERE time=? AND tech=? LIMIT 1",
                                new String[]{Long.toString(s.time()), s.tech()})) {
                            if (dup.moveToFirst()) continue;
                        }
                    }
                    ContentValues cv = new ContentValues();
                    cv.put("time", s.time());
                    cv.put("tech", s.tech());
                    cv.put("source", s.source());
                    cv.put("rsrp", s.rsrp());
                    cv.put("rsrq", s.rsrq());
                    cv.put("sinr", s.sinr());
                    cv.put("level", s.level());
                    cv.put("clock_offset", s.clockOffset());
                    if (s.subscriptionId() == null || s.subscriptionId() < 0) cv.putNull("subscription_id");
                    else cv.put("subscription_id", s.subscriptionId());
                    db.insertOrThrow("signal_samples", null, cv);
                }
            }
            if (clockState != null && replace) {
                db.execSQL("INSERT OR REPLACE INTO clock_state (id,clock_offset,needs_reconcile) VALUES (1,?,?)",
                        new Object[]{clockState.clockOffset(), clockState.needsReconcile() ? 1 : 0});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public static long databaseSizeBytes(Context context) {
        java.io.File dbFile = context.getDatabasePath("history.db");
        return dbFile != null && dbFile.isFile() ? dbFile.length() : 0L;
    }

    public synchronized long addSpeedTest(com.guard5g.speedtest.SpeedTestProvider.Result r) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("time", r.timestampWall());
        v.put("provider", r.providerName());
        v.put("server_name", r.serverName());
        v.put("server_url", r.serverUrl());
        v.put("connection_type", r.connectionType());
        v.put("carrier", r.carrier());
        v.put("mode", r.mode().label);
        v.put("download_mbps", r.downloadMbps());
        v.put("upload_mbps", r.uploadMbps());
        v.put("latency_ms", r.latencyMs());
        v.put("jitter_ms", r.jitterMs());
        v.put("bytes_transferred", r.bytesTransferred());
        v.put("duration_ms", r.durationMs());
        return db.insertOrThrow("speed_tests", null, v);
    }

    public synchronized List<SpeedTestEntry> speedTests() {
        return readSpeedTests(null);
    }

    public synchronized SpeedTestEntry speedTest(long id) {
        var records = readSpeedTests(id);
        return records.isEmpty() ? null : records.get(0);
    }

    private List<SpeedTestEntry> readSpeedTests(Long id) {
        List<SpeedTestEntry> list = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("speed_tests",
                new String[]{"id", "time", "provider", "server_name", "server_url", "connection_type",
                        "carrier", "mode", "download_mbps", "upload_mbps", "latency_ms", "jitter_ms",
                        "bytes_transferred", "duration_ms", "notes"},
                id == null ? null : "id = ?", id == null ? null : new String[]{Long.toString(id)},
                null, null, "time DESC, id DESC", "100")) {
            while (rows.moveToNext()) {
                list.add(new SpeedTestEntry(
                        rows.getLong(0), rows.getLong(1), rows.getString(2), rows.getString(3),
                        rows.getString(4), rows.getString(5), rows.getString(6), rows.getString(7),
                        rows.getDouble(8), rows.getDouble(9), rows.getDouble(10), rows.getDouble(11),
                        rows.getLong(12), rows.getLong(13), rows.getString(14)));
            }
        }
        return list;
    }

    public synchronized void updateSpeedTestNote(long id, String note) {
        ContentValues v = new ContentValues();
        if (note == null || note.isBlank()) v.putNull("notes");
        else v.put("notes", note.trim());
        getWritableDatabase().update("speed_tests", v, "id=?", new String[]{Long.toString(id)});
    }

    public synchronized void addSignalSample(long time, String tech, String source, int rsrp, int rsrq,
                                             int sinr, int level, long clockOffset, Integer subscriptionId) {
        if (tech == null || tech.isEmpty() || "Unavailable".equals(tech)) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put("time", time);
            cv.put("tech", tech);
            cv.put("source", source == null ? tech : source);
            cv.put("rsrp", rsrp);
            cv.put("rsrq", rsrq);
            cv.put("sinr", sinr);
            cv.put("level", level);
            cv.put("clock_offset", clockOffset);
            if (subscriptionId == null || subscriptionId < 0) cv.putNull("subscription_id");
            else cv.put("subscription_id", subscriptionId);
            db.insertOrThrow("signal_samples", null, cv);
            if (retentionMs != Long.MAX_VALUE) {
                db.delete("signal_samples", "time < ?", new String[]{Long.toString(time - retentionMs)});
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public synchronized List<SignalAnalytics.Sample> signalSamples(long from, long until, String techFilter, Integer subscriptionFilter) {
        List<SignalAnalytics.Sample> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT time,tech,source,rsrp,rsrq,sinr,level,clock_offset,subscription_id FROM signal_samples WHERE time>=? AND time<=?");
        List<String> args = new ArrayList<>();
        args.add(Long.toString(from));
        args.add(Long.toString(until));
        if (techFilter != null && !techFilter.isEmpty()) {
            sql.append(" AND tech=?");
            args.add(techFilter);
        }
        if (subscriptionFilter != null) {
            sql.append(" AND subscription_id=?");
            args.add(Integer.toString(subscriptionFilter));
        }
        sql.append(" ORDER BY time ASC LIMIT 2000");
        try (Cursor rows = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (rows.moveToNext()) {
                Integer sub = rows.isNull(8) ? null : rows.getInt(8);
                list.add(new SignalAnalytics.Sample(
                        rows.getLong(0), rows.getString(1), rows.getString(2),
                        rows.getInt(3), rows.getInt(4), rows.getInt(5), rows.getInt(6),
                        rows.getLong(7), sub));
            }
        }
        return list;
    }

    public synchronized void clearSignalSamplesOnly() {
        getWritableDatabase().delete("signal_samples", null, null);
    }

    public synchronized StorageStats storageStats(Context context) {
        long bytes = databaseSizeBytes(context);
        int events = countRows("events");
        int obs = countRows("observations");
        int sig = countRows("signal_samples");
        int spd = countRows("speed_tests");
        return new StorageStats(bytes, events, obs, sig, spd);
    }

    private int countRows(String table) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + table, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public synchronized void deleteSpeedTest(long id) {
        getWritableDatabase().delete("speed_tests", "id=?", new String[]{Long.toString(id)});
    }

    public synchronized void clearSpeedTests() {
        getWritableDatabase().delete("speed_tests", null, null);
    }

    public synchronized void clearEventsOnly() {
        getWritableDatabase().delete("events", null, null);
    }

    public synchronized <T> T runExclusive(java.util.function.Supplier<T> work) {
        return work.get();
    }

    public synchronized void clear() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("events", null, null);
            db.delete("observations", null, null);
            db.delete("observation_gaps", null, null);
            db.delete("speed_tests", null, null);
            db.delete("sim_labels", null, null);
            db.delete("signal_samples", null, null);
            db.execSQL("UPDATE clock_state SET clock_offset=0,needs_reconcile=0 WHERE id=1");
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
}
