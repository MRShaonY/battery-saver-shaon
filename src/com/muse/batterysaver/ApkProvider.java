package com.muse.batterysaver;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal framework-only replacement for AndroidX FileProvider.
 * Serves exactly one file — the downloaded update APK — to the system
 * installer, with grantUriPermissions so the installer can read it.
 * Not exported; access only via the URI permission granted on the intent.
 */
public class ApkProvider extends ContentProvider {
    public static final String AUTHORITY = "com.muse.batterysaver.apkprovider";
    private static final String FILE_NAME = "BatterySaverShaon.apk";

    private File updateFile() {
        if (getContext() == null) return null;
        File pending = Updater.pendingUpdateFile(getContext());
        if (pending != null) return pending;
        File dir = getContext().getExternalFilesDir(null);
        if (dir == null) dir = getContext().getCacheDir();
        return new File(new File(dir, "updates"), FILE_NAME);
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        if (!FILE_NAME.equals(uri.getLastPathSegment())) {
            throw new FileNotFoundException("Unknown file: " + uri);
        }
        File f = updateFile();
        if (f == null || !f.exists()) throw new FileNotFoundException("Update APK not downloaded");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        File f = updateFile();
        cursor.addRow(new Object[]{FILE_NAME, f != null && f.exists() ? f.length() : 0L});
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int update(Uri uri, ContentValues values, String selection,
                                String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}
