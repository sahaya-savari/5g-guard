package com.guard5g.update;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.text.format.Formatter;
import com.guard5g.AppUpdates;
import com.guard5g.R;
import com.guard5g.UpdateApkProvider;
import com.guard5g.ui.UiComponents;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/** Coordinates on-demand GitHub release checks, verified APK staging, and installer handoff. */
public final class UpdateController {
    private final Activity activity;
    private final ExecutorService executor;
    private final Consumer<String> linkOpener;
    private Future<?> updateTask;
    private AppUpdates.Cancellation updateCancellation;
    private boolean updating;

    public UpdateController(Activity activity, ExecutorService executor, Consumer<String> linkOpener) {
        this.activity = activity;
        this.executor = executor;
        this.linkOpener = linkOpener;
    }

    public void cleanupStaleStagedUpdateAsync() {
        executor.execute(() -> {
            try {
                removeStaleStagedUpdate();
            } catch (PackageManager.NameNotFoundException | IOException error) {
                android.util.Log.w("UpdateController", "Could not clean stale staged update", error);
            }
        });
    }

    public void removeStaleStagedUpdate() throws PackageManager.NameNotFoundException, IOException {
        File ready = AppUpdates.staged(activity);
        if (!ready.isFile() || AppUpdates.matchesInstalled(activity, ready)) return;
        if (!ready.delete() && ready.exists()) throw new IOException("Could not remove stale staged update.");
    }

    public void checkForUpdates() {
        if (updating) return;
        updating = true;
        AlertDialog progress = UiComponents.dialogBuilder(activity)
                .setTitle("Checking for updates")
                .setMessage("Looking for a signed APK on GitHub.")
                .setNegativeButton(activity.getString(R.string.polish_053), null)
                .create();
        progress.setOnDismissListener(dialog -> {
            if (updating) cancel();
        });
        progress.show();
        AppUpdates.Cancellation cancellation = new AppUpdates.Cancellation();
        updateCancellation = cancellation;
        updateTask = executor.submit(() -> {
            try {
                var installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                removeStaleStagedUpdate();
                var ready = AppUpdates.staged(activity);
                boolean prepared = ready.isFile() && AppUpdates.matchesInstalled(activity, ready);
                var release = prepared ? null : AppUpdates.latest(cancellation);
                activity.runOnUiThread(() -> {
                    finish(cancellation);
                    if (activity.isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    if (prepared) showInstall();
                    else if (release == null) showMessage("No APK available", "A public signed APK is not available for this update channel.");
                    else if (!AppUpdates.newer(release.tag(), installed.versionName)) {
                        showMessage("Up to date", "Installed version: " + installed.versionName);
                    } else {
                        String size = Formatter.formatFileSize(activity, release.bytes());
                        UiComponents.dialogBuilder(activity).setTitle("Update " + release.tag())
                                .setMessage("Download " + size + " from GitHub. Android will ask before installing.")
                                .setPositiveButton("Download", (d, w) -> downloadUpdate(release))
                                .setNegativeButton(activity.getString(R.string.polish_054), null).show();
                    }
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> {
                    finish(cancellation);
                    if (activity.isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    showMessage("Couldn't check for updates", "Check your connection and try again.");
                });
            }
        });
    }

    private void downloadUpdate(AppUpdates.Release release) {
        if (updating) return;
        updating = true;
        AlertDialog progress = UiComponents.dialogBuilder(activity)
                .setTitle("Downloading update")
                .setMessage("Checking the published checksum and signing certificate.")
                .setNegativeButton(activity.getString(R.string.polish_053), null)
                .create();
        progress.setOnDismissListener(dialog -> {
            if (updating) cancel();
        });
        progress.show();
        AppUpdates.Cancellation cancellation = new AppUpdates.Cancellation();
        updateCancellation = cancellation;
        updateTask = executor.submit(() -> {
            try {
                AppUpdates.download(activity, release, cancellation);
                activity.runOnUiThread(() -> {
                    finish(cancellation);
                    if (activity.isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    showInstall();
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> {
                    finish(cancellation);
                    if (activity.isDestroyed() || !progress.isShowing()) return;
                    progress.dismiss();
                    showMessage("Couldn't prepare the update", "Retry the download or check Releases for a compatible APK.");
                });
            }
        });
    }

    private void finish(AppUpdates.Cancellation cancellation) {
        if (updateCancellation != cancellation) return;
        updateCancellation = null;
        updateTask = null;
        updating = false;
    }

    public void cancel() {
        updating = false;
        AppUpdates.Cancellation cancellation = updateCancellation;
        updateCancellation = null;
        if (cancellation != null) cancellation.cancel();
        Future<?> task = updateTask;
        updateTask = null;
        if (task != null) task.cancel(true);
    }

    private void showInstall() {
        UiComponents.dialogBuilder(activity).setTitle("Update ready")
                .setMessage("Close active monitoring before installing. Android will ask you to confirm the update.")
                .setPositiveButton("Open installer", (d, w) -> openInstaller())
                .setNegativeButton("Later", null).show();
    }

    private void openInstaller() {
        try {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                UiComponents.dialogBuilder(activity).setTitle("Allow installs from 5G Guard")
                        .setMessage("Grant access in Android Settings. Then return to Updates and tap Check for updates to install the prepared APK.")
                        .setPositiveButton("Open Android Settings", (d, w) -> {
                            try {
                                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + activity.getPackageName())));
                            } catch (ActivityNotFoundException error) {
                                showMessage("Install setting unavailable", "Open Releases to view the APK.");
                            }
                        }).setNegativeButton(activity.getString(R.string.polish_054), null).show();
                return;
            }
            activity.startActivity(new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(UpdateApkProvider.apkUri(activity), UpdateApkProvider.MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (ActivityNotFoundException | SecurityException error) {
            showMessage("Installer unavailable", "Open Releases to view the APK.");
        }
    }

    private void showMessage(String title, String message) {
        UiComponents.dialogBuilder(activity).setTitle(title).setMessage(message)
                .setNeutralButton("Open Releases", (d, w) -> linkOpener.accept(AppUpdates.REPO + "/releases"))
                .setPositiveButton(activity.getString(R.string.polish_052), null).show();
    }
}
