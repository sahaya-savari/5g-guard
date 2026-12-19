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

    @Test public void validatesEveryComponentBeforeComparingVersions() {
        assertFalse(AppUpdates.newer("2.0.999999999999999", "1.0.0"));
        assertFalse(AppUpdates.newer("2.0.1", "1.999999999999999.0"));
        assertFalse(AppUpdates.newer(null, "1.0.0"));
        assertFalse(AppUpdates.newer("v2.0.0", null));
    }

    @Test public void redirectsStayOnExpectedHttpsOrigins() throws Exception {
        var base = new java.net.URL(AppUpdates.REPO);
        assertEquals("github.com", AppUpdates.downloadRedirect(base, "/asset").getHost());
        String signed = "https://release-assets.githubusercontent.com/item?sig=example";
        assertEquals(signed, AppUpdates.downloadRedirect(base, signed).toString());
        for (String invalid : new String[]{null, " ", "http://github.com", "//github.com.invalid",
                "https://name@github.com/file", "https://github.com:8443/file"}) {
            try {
                AppUpdates.downloadRedirect(base, invalid);
                fail("Unexpected redirect allowed");
            } catch (java.io.IOException expected) { }
        }
    }
}
