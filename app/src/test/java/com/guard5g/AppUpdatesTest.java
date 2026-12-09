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

    @Test public void rejectsMissingUnpublishedOrInvalidReleaseAssets() {
        String validDigest = "sha256:" + "a".repeat(64);
        String validUrl = AppUpdates.REPO + "/releases/download/v2.0.0/" + AppUpdates.ASSET;

        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", false, false, "other.apk", "uploaded", validUrl, 1024, validDigest));
        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", false, false, AppUpdates.ASSET, "starter", validUrl, 1024, validDigest));
        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", true, false, AppUpdates.ASSET, "uploaded", validUrl, 1024, validDigest));
        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", false, true, AppUpdates.ASSET, "uploaded", validUrl, 1024, validDigest));
        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", false, false, AppUpdates.ASSET, "uploaded", validUrl, 0, validDigest));
        assertNull(AppUpdates.validateReleaseAsset("v2.0.0", false, false, AppUpdates.ASSET, "uploaded", validUrl, 1024, "sha256:short"));

        AppUpdates.Release ok = AppUpdates.validateReleaseAsset(
                "v2.0.0", false, false, AppUpdates.ASSET, "uploaded", validUrl, 2048, validDigest);
        assertNotNull(ok);
        assertEquals("v2.0.0", ok.tag());
        assertEquals("a".repeat(64), ok.digest());
        assertEquals(2048, ok.bytes());
    }
}
