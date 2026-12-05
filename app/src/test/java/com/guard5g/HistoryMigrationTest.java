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
            for (String migration : History.V2) sql.execute(migration);
            database.commit();
            try (var event = sql.executeQuery("SELECT * FROM events WHERE id=42")) {
                assertTrue(event.next());
                assertEquals(1000, event.getLong("time"));
                assertEquals("Switched to 4G", event.getString("title"));
                assertNull(event.getObject("end_time"));
                assertNull(event.getObject("suppression"));
            }
            sql.execute("INSERT INTO observations VALUES (1000,1500,'4G')");
            sql.execute("INSERT INTO observation_gaps VALUES (1500,1800)");
            sql.execute("UPDATE events SET end_time=1500,suppression='User chose 4G' WHERE id=42");
            try (var row = sql.executeQuery("SELECT end_time,suppression FROM events WHERE id=42")) {
                assertTrue(row.next());
                assertEquals(1500, row.getLong("end_time"));
                assertEquals("User chose 4G", row.getString("suppression"));
            }
        }
    }
}
