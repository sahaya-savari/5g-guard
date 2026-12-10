package com.guard5g;

import android.content.Context;
import android.content.pm.PackageManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public final class AppUpdates {
    public static final String REPO = "https://github.com/sahaya-savari/5g-guard";
    public static final String ASSET = "5g-guard.apk";
    private static final long MAX_APK = 64 * 1024 * 1024L;
    private static final String API = "https://api.github.com/repos/sahaya-savari/5g-guard/releases/latest";
    public record Release(String tag, String url, String digest, long bytes) {}

    public static final class Cancellation {
        private volatile HttpsURLConnection active;
        private volatile boolean cancelled;

        public void cancel() {
            cancelled = true;
            HttpsURLConnection request = active;
            if (request != null) {
                Thread disconnect = new Thread(request::disconnect, "guard-update-cancel");
                disconnect.setDaemon(true);
                disconnect.start();
            }
        }

        void check() throws InterruptedIOException {
            if (cancelled || Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException("Update request cancelled.");
            }
        }

        HttpsURLConnection connect(String url) throws IOException {
            check();
            HttpsURLConnection request = AppUpdates.connect(url);
            active = request;
            try {
                check();
                return request;
            } catch (InterruptedIOException cancelled) {
                disconnect(request);
                throw cancelled;
            }
        }

        void disconnect(HttpsURLConnection request) {
            if (active == request) active = null;
            request.disconnect();
        }
    }

    static Release latest() throws Exception {
        return latest(new Cancellation());
    }

    public static Release latest(Cancellation cancellation) throws Exception {
        HttpsURLConnection request = cancellation.connect(API);
        try {
            cancellation.check();
            int responseCode = request.getResponseCode();
            if (responseCode == 404) return null;
            if (responseCode != 200) throw new IOException("Release service is unavailable.");
            try (var input = request.getInputStream()) {
                var payload = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                long deadline = android.os.SystemClock.elapsedRealtime() + 15000;
                while ((count = input.read(buffer)) != -1) {
                    cancellation.check();
                    if (payload.size() + count > 262144 || android.os.SystemClock.elapsedRealtime() > deadline) {
                        throw new IOException("Release metadata exceeded the check limit.");
                    }
                    payload.write(buffer, 0, count);
                }
                cancellation.check();
                var release = new JSONObject(new String(payload.toByteArray(), StandardCharsets.UTF_8));
                String tag = release.getString("tag_name");
                boolean draft = release.optBoolean("draft");
                boolean prerelease = release.optBoolean("prerelease");
                var assets = release.getJSONArray("assets");
                for (int i = 0; i < assets.length(); i++) {
                    var asset = assets.getJSONObject(i);
                    Release validated = validateReleaseAsset(
                            tag,
                            draft,
                            prerelease,
                            asset.optString("name"),
                            asset.optString("state"),
                            asset.optString("browser_download_url"),
                            asset.optLong("size"),
                            asset.optString("digest"));
                    if (validated != null) return validated;
                }
                return null;
            }
        } finally { cancellation.disconnect(request); }
    }

    static Release validateReleaseAsset(
            String tag,
            boolean draft,
            boolean prerelease,
            String name,
            String state,
            String url,
            long bytes,
            String digest) {
        if (tag == null || !tag.matches("v?[0-9]+\\.[0-9]+\\.[0-9]+") || draft || prerelease) return null;
        if (!ASSET.equals(name) || !"uploaded".equals(state)) return null;
        if (url == null || digest == null) return null;
        if (url.equals(REPO + "/releases/download/" + tag + "/" + ASSET)
                && bytes > 0 && bytes <= MAX_APK && digest.matches("sha256:[0-9a-f]{64}")) {
            return new Release(tag, url, digest.substring(7), bytes);
        }
        return null;
    }

    public static boolean newer(String release, String installed) {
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

    public static File staged(Context context) { return new File(context.getCacheDir(), ASSET); }

    public static File download(Context context, Release release) throws Exception {
        return download(context, release, new Cancellation());
    }

    public static File download(Context context, Release release, Cancellation cancellation) throws Exception {
        cancellation.check();
        File partial = File.createTempFile("guard-update-", ".apk", context.getCacheDir());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            HttpsURLConnection request = cancellation.connect(release.url());
            try {
                int responseCode = request.getResponseCode();
                for (int hop = 0; responseCode / 100 == 3 && hop < 3; hop++) {
                    cancellation.check();
                    URL target = new URL(request.getURL(), request.getHeaderField("Location"));
                    if (!"https".equals(target.getProtocol()) ||
                            !("github.com".equals(target.getHost()) || "release-assets.githubusercontent.com".equals(target.getHost()) ||
                                    "objects.githubusercontent.com".equals(target.getHost()))) throw new IOException("Unexpected download host.");
                    cancellation.disconnect(request);
                    request = cancellation.connect(target.toString());
                    responseCode = request.getResponseCode();
                }
                if (responseCode != 200) throw new IOException("Update download unavailable.");
                try (var input = request.getInputStream(); var output = new FileOutputStream(partial)) {
                    byte[] buffer = new byte[16384];
                    long total = 0;
                    long deadline = android.os.SystemClock.elapsedRealtime() + 120000;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        cancellation.check();
                        total += count;
                        if (total > release.bytes() || android.os.SystemClock.elapsedRealtime() > deadline) {
                            throw new IOException("Update download interrupted.");
                        }
                        digest.update(buffer, 0, count);
                        output.write(buffer, 0, count);
                    }
                    cancellation.check();
                    if (total != release.bytes() || !release.digest().equals(hex(digest.digest()))) {
                        throw new IOException("The download did not match the published checksum.");
                    }
                }
            } finally { cancellation.disconnect(request); }
            cancellation.check();
            if (!matchesInstalled(context, partial)) throw new IOException("This APK cannot update the installed app.");
            cancellation.check();
            File ready = staged(context);
            replaceStaged(partial, ready);
            return ready;
        } finally { partial.delete(); }
    }

    static void replaceStaged(File partial, File ready) throws IOException {
        if (ready.exists() && !ready.delete()) throw new IOException("Could not remove the previous staged update.");
        if (!partial.renameTo(ready)) throw new IOException("Could not prepare the update file.");
    }

    private static String hex(byte[] hash) {
        StringBuilder result = new StringBuilder(hash.length * 2);
        for (byte value : hash) {
            result.append(Character.forDigit((value & 0xff) >>> 4, 16));
            result.append(Character.forDigit(value & 15, 16));
        }
        return result.toString();
    }

    public static boolean matchesInstalled(Context context, File file) throws PackageManager.NameNotFoundException {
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
