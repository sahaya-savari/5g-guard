package com.guard5g;

import android.content.Context;
import android.content.pm.PackageManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

final class AppUpdates {
    static final String REPO = "https://github.com/sahaya-savari/5g-guard";
    static final String ASSET = "5g-guard.apk";
    private static final long MAX_APK = 64 * 1024 * 1024L;
    private static final String API = "https://api.github.com/repos/sahaya-savari/5g-guard/releases/latest";
    record Release(String tag, String url, String digest, long bytes) {}

    static Release latest() throws Exception {
        HttpsURLConnection request = connect(API);
        try {
            if (request.getResponseCode() == 404) return null;
            if (request.getResponseCode() != 200) throw new IOException("Release service is unavailable.");
            try (var input = request.getInputStream()) {
                var payload = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                long deadline = android.os.SystemClock.elapsedRealtime() + 15000;
                while ((count = input.read(buffer)) != -1) {
                    if (payload.size() + count > 262144 || android.os.SystemClock.elapsedRealtime() > deadline) {
                        throw new IOException("Release metadata exceeded the check limit.");
                    }
                    payload.write(buffer, 0, count);
                }
                var release = new JSONObject(new String(payload.toByteArray(), StandardCharsets.UTF_8));
                String tag = release.getString("tag_name");
                if (!tag.matches("v?[0-9]+\\.[0-9]+\\.[0-9]+") || release.optBoolean("draft") || release.optBoolean("prerelease")) return null;
                var assets = release.getJSONArray("assets");
                for (int i = 0; i < assets.length(); i++) {
                    var asset = assets.getJSONObject(i);
                    if (!ASSET.equals(asset.optString("name")) || !"uploaded".equals(asset.optString("state"))) continue;
                    String url = asset.optString("browser_download_url");
                    long bytes = asset.optLong("size");
                    String digest = asset.optString("digest");
                    if (url.equals(REPO + "/releases/download/" + tag + "/" + ASSET)
                            && bytes > 0 && bytes <= MAX_APK && digest.matches("sha256:[0-9a-f]{64}")) {
                        return new Release(tag, url, digest.substring(7), bytes);
                    }
                }
                return null;
            }
        } finally { request.disconnect(); }
    }

    static boolean newer(String release, String installed) {
        if (!release.matches("v?[0-9]+\\.[0-9]+\\.[0-9]+") ||
                !installed.matches("[0-9]+\\.[0-9]+\\.[0-9]+")) return false;
        String[] remote = release.replaceFirst("^v", "").split("\\.");
        String[] local = installed.split("\\.");
        if (remote.length != 3 || local.length != 3) return false;
        try {
            for (int i = 0; i < 3; i++) {
                int difference = Integer.compare(Integer.parseInt(remote[i]), Integer.parseInt(local[i]));
                if (difference != 0) return difference > 0;
            }
        } catch (NumberFormatException invalid) { return false; }
        return false;
    }

    static File staged(Context context) { return new File(context.getCacheDir(), ASSET); }

    static File download(Context context, Release release) throws Exception {
        File partial = File.createTempFile("guard-update-", ".apk", context.getCacheDir());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            HttpsURLConnection request = connect(release.url());
            try {
                for (int hop = 0; request.getResponseCode() / 100 == 3 && hop < 3; hop++) {
                    URL target = new URL(request.getURL(), request.getHeaderField("Location"));
                    if (!"https".equals(target.getProtocol()) ||
                            !("github.com".equals(target.getHost()) || "release-assets.githubusercontent.com".equals(target.getHost()) ||
                                    "objects.githubusercontent.com".equals(target.getHost()))) throw new IOException("Unexpected download host.");
                    request.disconnect();
                    request = connect(target.toString());
                }
                if (request.getResponseCode() != 200) throw new IOException("Update download unavailable.");
                try (var input = request.getInputStream(); var output = new FileOutputStream(partial)) {
                    byte[] buffer = new byte[16384];
                    long total = 0;
                    long deadline = android.os.SystemClock.elapsedRealtime() + 120000;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > release.bytes() || android.os.SystemClock.elapsedRealtime() > deadline ||
                                Thread.currentThread().isInterrupted()) throw new IOException("Update download interrupted.");
                        digest.update(buffer, 0, count);
                        output.write(buffer, 0, count);
                    }
                    if (total != release.bytes() || !release.digest().equals(hex(digest.digest()))) {
                        throw new IOException("The download did not match the published checksum.");
                    }
                }
            } finally { request.disconnect(); }
            if (!matchesInstalled(context, partial)) throw new IOException("This APK cannot update the installed app.");
            File ready = staged(context);
            if (!partial.renameTo(ready)) throw new IOException("Could not prepare the update file.");
            return ready;
        } finally { partial.delete(); }
    }

    private static String hex(byte[] hash) {
        StringBuilder result = new StringBuilder(hash.length * 2);
        for (byte value : hash) {
            result.append(Character.forDigit((value & 0xff) >>> 4, 16));
            result.append(Character.forDigit(value & 15, 16));
        }
        return result.toString();
    }

    static boolean matchesInstalled(Context context, File file) throws PackageManager.NameNotFoundException {
        var manager = context.getPackageManager();
        var installed = manager.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
        var candidate = manager.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (candidate == null || !installed.packageName.equals(candidate.packageName) ||
                candidate.getLongVersionCode() <= installed.getLongVersionCode() ||
                candidate.signingInfo == null || installed.signingInfo == null) return false;
        if (candidate.applicationInfo == null || candidate.applicationInfo.minSdkVersion > android.os.Build.VERSION.SDK_INT) return false;
        var candidateSigners = candidate.signingInfo.getApkContentsSigners();
        var installedSigners = installed.signingInfo.getApkContentsSigners();
        return candidateSigners != null && candidateSigners.length > 0 && Arrays.equals(candidateSigners, installedSigners);
    }

    private static HttpsURLConnection connect(String url) throws IOException {
        var request = (HttpsURLConnection) new URL(url).openConnection();
        request.setInstanceFollowRedirects(false);
        request.setConnectTimeout(10000);
        request.setReadTimeout(10000);
        request.setRequestProperty("User-Agent", "5G-Guard-Update");
        return request;
    }
}
