package com.guard5g;

import java.sql.DriverManager;
import org.junit.Test;
import static org.junit.Assert.*;

public class HistoryMigrationTest {
    @Test public void upgradesRealSqliteWithoutReplacingExistingEvents() throws Exception {
        try (var database = DriverManager.getConnection("jdbc:sqlite::memory:"); var sql = database.createStatement()) {
            sql.execute("CREATE TABLE events (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, title TEXT NOT NULL)");
            sql.execute("INSERT INTO events VALUES (42,1000,'Switched to 4G')");
            database.setAutoCommit(false);
            for (String migration : History.migrations(1, 6)) sql.execute(migration);
            database.commit();
            boolean endIndexCreated = false;
            try (var index = sql.executeQuery("PRAGMA index_list(observations)")) {
                while (index.next()) if ("observations_end_idx".equals(index.getString("name"))) endIndexCreated = true;
            }
            assertTrue(endIndexCreated);
            try (var event = sql.executeQuery("SELECT * FROM events WHERE id=42")) {
                assertTrue(event.next());
                assertEquals(1000, event.getLong("time"));
                assertEquals("Switched to 4G", event.getString("title"));
                assertNull(event.getObject("end_time"));
                assertNull(event.getObject("suppression"));
                assertEquals("legacy", event.getString("event_type"));
                assertNull(event.getObject("old_state"));
                assertEquals(0, event.getLong("clock_offset"));
            }
            sql.execute("INSERT INTO observations (start,end,connection) VALUES (1000,1500,'4G')");
            sql.execute("INSERT INTO observation_gaps (start,end) VALUES (1500,1800)");
            try (var row = sql.executeQuery("SELECT clock_offset FROM observations WHERE start=1000")) {
                assertTrue(row.next());
                assertEquals(0, row.getLong(1));
            }
            try (var row = sql.executeQuery("SELECT clock_offset FROM observation_gaps WHERE start=1500")) {
                assertTrue(row.next());
                assertEquals(0, row.getLong(1));
            }
            sql.execute("UPDATE events SET end_time=1500,suppression='User chose 4G' WHERE id=42");
            try (var row = sql.executeQuery("SELECT end_time,suppression FROM events WHERE id=42")) {
                assertTrue(row.next());
                assertEquals(1500, row.getLong("end_time"));
                assertEquals("User chose 4G", row.getString("suppression"));
            }
            sql.execute("INSERT INTO events (id,time,title,event_type,old_state,new_state,subscription_id) VALUES (43,2000,'5G -> 4G','radio_transition','5G','4G',7)");
            try (var row = sql.executeQuery("SELECT event_type,old_state,new_state,subscription_id FROM events WHERE id=43")) {
                assertTrue(row.next());
                assertEquals("radio_transition", row.getString("event_type"));
                assertEquals("5G", row.getString("old_state"));
                assertEquals("4G", row.getString("new_state"));
                assertEquals(7, row.getInt("subscription_id"));
            }
            sql.execute("INSERT INTO events (id,time,title,event_type,source,incident_id) VALUES (44,3000,'Recovery guide opened','recovery_guide','notification_action','incident-1')");
            try (var row = sql.executeQuery("SELECT source,incident_id FROM events WHERE id=44")) {
                assertTrue(row.next());
                assertEquals("notification_action", row.getString("source"));
                assertEquals("incident-1", row.getString("incident_id"));
            }
            sql.execute("INSERT INTO events (id,time,title,event_type,clock_offset) VALUES (45,900,'Clock adjusted','clock_adjustment',3600000)");
            sql.execute("INSERT INTO events (id,time,title,event_type,clock_offset) VALUES (46,800,'Clock adjusted again','clock_adjustment',7200000)");
            try (var row = sql.executeQuery(
                    "SELECT clock_offset FROM events WHERE event_type='clock_adjustment' ORDER BY id DESC LIMIT 1")) {
                assertTrue(row.next());
                assertEquals(7200000, row.getLong(1));
            }
            for (String migration : History.migrations(6, 7)) sql.execute(migration);
            try (var row = sql.executeQuery("SELECT clock_offset FROM clock_state WHERE id=1")) {
                assertTrue(row.next());
                assertEquals(7200000, row.getLong(1));
            }
            sql.execute("DELETE FROM events WHERE time < 10000");
            try (var row = sql.executeQuery("SELECT clock_offset FROM clock_state WHERE id=1")) {
                assertTrue(row.next());
                assertEquals(7200000, row.getLong(1));
            }
            assertEquals(7200000, History.restoreClockOffset(7200000, true, true, 10800000L));
            assertEquals(10800000, History.restoreClockOffset(7200000, true, false, 10800000L));
            assertEquals(7200000, History.restoreClockOffset(7200000, true, false, null));
            assertEquals(7200000, History.restoreClockOffset(7200000, false, false, 10800000L));

            for (String migration : History.migrations(7, 8)) sql.execute(migration);
            sql.execute("INSERT INTO speed_tests (time,provider,server_name,server_url,connection_type,carrier,mode,download_mbps,upload_mbps,latency_ms,jitter_ms,bytes_transferred,duration_ms) VALUES (5000,'LibreSpeed-compatible HTTPS','example.com','https://example.com/','5G','Carrier','Balanced',120.5,25.0,18.2,2.1,50000000,12000)");
            try (var row = sql.executeQuery("SELECT download_mbps,mode FROM speed_tests")) {
                assertTrue(row.next());
                assertEquals(120.5, row.getDouble(1), 0.01);
                assertEquals("Balanced", row.getString(2));
            }
            for (String migration : History.migrations(8, 9)) sql.execute(migration);
            sql.execute("INSERT INTO sim_labels (subscription_id,label,updated_at) VALUES (2,'Carrier B',5000)");
            try (var row = sql.executeQuery("SELECT label FROM sim_labels WHERE subscription_id=2")) {
                assertTrue(row.next());
                assertEquals("Carrier B", row.getString(1));
            }
            for (String migration : History.migrations(9, 10)) sql.execute(migration);
            sql.execute("INSERT INTO signal_samples (time,tech,source,rsrp,rsrq,sinr,level,clock_offset,subscription_id) VALUES (6000,'5G NR','NR-SS',-88,-9,16,4,0,2)");
            try (var row = sql.executeQuery("SELECT tech,rsrp,sinr FROM signal_samples WHERE time=6000")) {
                assertTrue(row.next());
                assertEquals("5G NR", row.getString(1));
                assertEquals(-88, row.getInt(2));
                assertEquals(16, row.getInt(3));
            }
            sql.execute("UPDATE speed_tests SET notes='Indoor check' WHERE time=5000");
            try (var row = sql.executeQuery("SELECT notes FROM speed_tests WHERE time=5000")) {
                assertTrue(row.next());
                assertEquals("Indoor check", row.getString(1));
            }
        }
    }
}
