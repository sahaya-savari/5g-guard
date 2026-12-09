package com.guard5g;

import java.io.File;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;

public class AppUpdatesTest {
    @Test public void comparesNumericVersionsAcrossComponents() {
        assertTrue(AppUpdates.newer("v0.10.0", "0.9.9"));
        assertTrue(AppUpdates.newer("1.0.0", "0.99.99"));
        assertFalse(AppUpdates.newer("v0.4.9", "0.5.0"));
        assertFalse(AppUpdates.newer("v0.5.0", "0.5.0"));
    }

    @Test public void rejectsNonStableOrMalformedVersions() {
        assertFalse(AppUpdates.newer("v1.0.0-rc1", "0.5.0"));
        assertFalse(AppUpdates.newer("0.6.0.0", "0.5.0"));
        assertFalse(AppUpdates.newer("v1.0.", "0.5.0"));
    }

    @Test(expected = InterruptedIOException.class)
    public void cancelledUpdateRequestsCannotStartOrContinue() throws Exception {
        AppUpdates.Cancellation cancellation = new AppUpdates.Cancellation();
        cancellation.cancel();
        cancellation.check();
    }

    @Test public void replacesAnExistingStagedApk() throws Exception {
        File directory = Files.createTempDirectory("guard-update-test").toFile();
        File ready = new File(directory, AppUpdates.ASSET);
        File partial = new File(directory, "partial.apk");
        try {
            Files.write(ready.toPath(), "old".getBytes(StandardCharsets.UTF_8));
            Files.write(partial.toPath(), "new".getBytes(StandardCharsets.UTF_8));
            AppUpdates.replaceStaged(partial, ready);
            assertEquals("new", new String(Files.readAllBytes(ready.toPath()), StandardCharsets.UTF_8));
            assertFalse(partial.exists());
        } finally {
            Files.deleteIfExists(ready.toPath());
            Files.deleteIfExists(partial.toPath());
            Files.deleteIfExists(directory.toPath());
        }
    }
}
