package com.guard5g;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

public final class UpdateApkProvider extends ContentProvider {
    public static final String MIME = "application/vnd.android.package-archive";
    static final Uri APK_URI = Uri.parse("content://com.guard5g.update/" + AppUpdates.ASSET);

    public static Uri apkUri(android.content.Context context) {
        if (context == null) return APK_URI;
        return Uri.parse("content://" + context.getPackageName() + ".update/" + AppUpdates.ASSET);
    }

    private boolean isAuthorizedUri(Uri uri) {
        return uri != null && (apkUri(getContext()).equals(uri) || APK_URI.equals(uri));
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return isAuthorizedUri(uri) ? MIME : null; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!isAuthorizedUri(uri) || !"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(AppUpdates.staged(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        if (!isAuthorizedUri(uri)) return null;
        File file = AppUpdates.staged(getContext());
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        if (file.isFile()) {
            MatrixCursor.RowBuilder row = cursor.newRow();
            for (String column : columns) {
                if (OpenableColumns.DISPLAY_NAME.equals(column)) row.add(file.getName());
                else if (OpenableColumns.SIZE.equals(column)) row.add(file.length());
                else row.add(null);
            }
        }
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
}
