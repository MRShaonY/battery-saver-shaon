package com.muse.batterysaver;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * In-app updates from GitHub Releases (public repository, no token ever).
 * Checks https://api.github.com/repos/{owner}/{repo}/releases/latest,
 * compares tag_name (vX.Y) with the installed versionName, downloads the
 * .apk asset and hands it to the system installer via ApkProvider.
 * The repository slug is user-configurable in Settings (owner/repo).
 */
public final class Updater {
    private Updater() {}

    /** Notified (main thread) when a check finds/clears an available update,
     *  so the Home banner can refresh. */
    public interface UpdateListener { void onUpdateStateChanged(); }
    private static UpdateListener listener;
    public static void setUpdateListener(UpdateListener l) { listener = l; }
    private static void notifyListener() {
        if (listener != null) listener.onUpdateStateChanged();
    }

    private static final long AUTO_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000; // 6 hours
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Normalise user input ("https://github.com/owner/repo.git") to "owner/repo", or null. */
    public static String normaliseSlug(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.startsWith("https://github.com/")) s = s.substring("https://github.com/".length());
        else if (s.startsWith("http://github.com/")) s = s.substring("http://github.com/".length());
        else if (s.startsWith("github.com/")) s = s.substring("github.com/".length());
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".git")) s = s.substring(0, s.length() - 4);
        if (!s.matches("[A-Za-z0-9][A-Za-z0-9_.-]*/[A-Za-z0-9][A-Za-z0-9_.-]*")) return null;
        return s;
    }

    public static String currentVersion(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            if (v != null && v.length() > 0) return v;
        } catch (Exception ignored) {}
        return "1.10";
    }

    /** Compare dotted versions; returns >0 if a is newer than b. */
    static int compareVersions(String a, String b) {
        String[] pa = stripV(a).split("\\.");
        String[] pb = stripV(b).split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int va = i < pa.length ? leadingNumber(pa[i]) : 0;
            int vb = i < pb.length ? leadingNumber(pb[i]) : 0;
            if (va != vb) return va - vb;
        }
        return 0;
    }

    private static String stripV(String v) {
        if (v == null) return "0";
        v = v.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        return v;
    }

    private static int leadingNumber(String s) {
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        if (i == 0) return 0;
        try { return Integer.parseInt(s.substring(0, i)); } catch (Exception e) { return 0; }
    }

    private static boolean isOnline(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return false;
        }
    }

    /** Silent auto-check on app open: at most once per 6h, online only, no UI unless an update exists. */
    public static void maybeAutoCheck(final Activity activity) {
        String slug = normaliseSlug(Prefs.githubRepo(activity));
        if (slug == null) return;
        long now = System.currentTimeMillis();
        if (now - Prefs.lastUpdateCheck(activity) < AUTO_CHECK_INTERVAL_MS) return;
        if (!isOnline(activity)) return;
        Prefs.setLastUpdateCheck(activity, now);
        check(activity, false);
    }

    /** Manual check from Settings: always reports a result. */
    public static void checkManually(final Activity activity) {
        String slug = normaliseSlug(Prefs.githubRepo(activity));
        if (slug == null) {
            new AlertDialog.Builder(activity)
                    .setTitle("Set your GitHub repository")
                    .setMessage("To enable in-app updates, enter your public GitHub repository "
                            + "above in the form owner/repo (for example MRShaonY/battery-saver-shaon), "
                            + "tap Save, then tap Check for updates again.\n\n"
                            + "The repository must be public, and each release must attach "
                            + "BatterySaverShaon.apk with a tag like v1.7.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        if (!isOnline(activity)) {
            toast(activity, "No internet connection. Connect and try again.");
            return;
        }
        Prefs.setLastUpdateCheck(activity, System.currentTimeMillis());
        toast(activity, "Checking for updates...");
        check(activity, true);
    }

    private static void check(final Activity activity, final boolean manual) {
        final String slug = normaliseSlug(Prefs.githubRepo(activity));
        if (slug == null) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject release = fetchLatestRelease(slug);
                    final String tag = release.optString("tag_name", "");
                    final String notes = release.optString("body", "");
                    String apkUrl = null;
                    long apkSize = -1;
                    JSONArray assets = release.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.optJSONObject(i);
                            if (a == null) continue;
                            String name = a.optString("name", "");
                            if (name.toLowerCase().endsWith(".apk")) {
                                // Prefer the canonical asset name if several APKs are attached.
                                if (apkUrl == null || "BatterySaverShaon.apk".equals(name)) {
                                    apkUrl = a.optString("browser_download_url", null);
                                    apkSize = a.optLong("size", -1);
                                }
                            }
                        }
                    }
                    final String url = apkUrl;
                    final long size = apkSize;
                    final String current = currentVersion(activity);
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (activity.isFinishing()) return;
                            if (tag.length() == 0) {
                                if (manual) errorDialog(activity,
                                        "The latest release has no version tag (expected a tag like v1.7).");
                                return;
                            }
                            if (compareVersions(tag, current) <= 0) {
                                Prefs.clearAvailableUpdate(activity);
                                notifyListener();
                                if (manual) {
                                    new AlertDialog.Builder(activity)
                                            .setTitle("You're up to date")
                                            .setMessage("Battery Saver Shaon " + current
                                                    + " is the latest version (latest release: "
                                                    + stripV(tag) + ").")
                                            .setPositiveButton("OK", null)
                                            .show();
                                }
                                return;
                            }
                            if (url == null || url.length() == 0) {
                                if (manual) errorDialog(activity,
                                        "Version " + stripV(tag) + " is available, but the release "
                                                + "has no APK file attached. Attach BatterySaverShaon.apk "
                                                + "to the GitHub release and try again.");
                                return;
                            }
                            Prefs.setAvailableUpdate(activity, stripV(tag), url, size);
                            notifyListener();
                            // Auto-check: the prominent Home banner announces it
                            // (no surprise dialog). Manual check: dialog as before.
                            if (manual) {
                                showUpdateDialog(activity, stripV(tag), current, notes, url, size);
                            }
                        }
                    });
                } catch (final Exception e) {
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (manual && !activity.isFinishing()) {
                                errorDialog(activity, "Could not check for updates. "
                                        + "Make sure the repository " + slug + " exists, is public, "
                                        + "and has at least one release.\n\n(" + e.getMessage() + ")");
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private static JSONObject fetchLatestRelease(String slug) throws Exception {
        URL url = new URL("https://api.github.com/repos/" + slug + "/releases/latest");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "BatterySaverShaon-Updater");
        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            throw new Exception("GitHub returned HTTP " + code);
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), "UTF-8"));
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();
        return new JSONObject(sb.toString());
    }

    private static void showUpdateDialog(final Activity activity, final String newVersion,
                                         String current, String notes,
                                         final String apkUrl, final long apkSize) {
        String excerpt = notes == null ? "" : notes.trim();
        if (excerpt.length() > 600) excerpt = excerpt.substring(0, 600) + "...";
        String msg = "Version " + newVersion + " is available (you have " + current + ").";
        if (apkSize > 0) msg += "\nDownload size: " + Math.max(1, apkSize / 1024) + " KB.";
        if (excerpt.length() > 0) msg += "\n\nWhat's new:\n" + excerpt;
        new AlertDialog.Builder(activity)
                .setTitle("Update available")
                .setMessage(msg)
                .setPositiveButton("Download & install", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        downloadAndInstall(activity, apkUrl);
                    }
                })
                .setNegativeButton("Later", null)
                .show();
    }

    private static void downloadAndInstall(final Activity activity, final String apkUrl) {
        final ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        final TextView label = new TextView(activity);
        label.setText("Downloading update...");
        label.setPadding(0, 24, 0, 16);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, pad / 2);
        box.addView(label);
        box.addView(bar);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Downloading update")
                .setView(box)
                .setCancelable(false)
                .create();
        dialog.show();

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File dir = activity.getExternalFilesDir(null);
                    if (dir == null) dir = activity.getCacheDir();
                    File updates = new File(dir, "updates");
                    if (!updates.exists()) updates.mkdirs();
                    final File target = new File(updates, "BatterySaverShaon.apk");
                    download(apkUrl, target, new ProgressListener() {
                        @Override public void onProgress(final int percent, final long done, final long total) {
                            MAIN.post(new Runnable() {
                                @Override public void run() {
                                    if (percent >= 0) {
                                        bar.setIndeterminate(false);
                                        bar.setProgress(percent);
                                        label.setText("Downloading update... " + percent + "%");
                                    } else {
                                        bar.setIndeterminate(true);
                                        label.setText("Downloading update... " + (done / 1024) + " KB");
                                    }
                                }
                            });
                        }
                    });
                    Prefs.setPendingUpdatePath(activity, target.getAbsolutePath());
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            dialog.dismiss();
                            installDownloaded(activity, target);
                        }
                    });
                } catch (final Exception e) {
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            dialog.dismiss();
                            if (!activity.isFinishing()) {
                                errorDialog(activity, "Download failed. Check your connection "
                                        + "and try again.\n\n(" + e.getMessage() + ")");
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private interface ProgressListener {
        void onProgress(int percent, long done, long total);
    }

    private static void download(String apkUrl, File target, ProgressListener listener) throws Exception {
        URL url = new URL(apkUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "BatterySaverShaon-Updater");
        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            throw new Exception("Download server returned HTTP " + code);
        }
        long total = conn.getContentLength();
        InputStream in = conn.getInputStream();
        FileOutputStream out = new FileOutputStream(target);
        byte[] buf = new byte[16384];
        long done = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            done += n;
            listener.onProgress(total > 0 ? (int) (done * 100 / total) : -1, done, total);
        }
        out.flush();
        out.close();
        in.close();
        conn.disconnect();
        if (done == 0) throw new Exception("Downloaded file was empty");
    }

    /** Launch the system installer for a downloaded update APK. */
    public static void installDownloaded(final Activity activity, File apk) {
        if (apk == null || !apk.exists()) {
            toast(activity, "Downloaded update not found. Please check for updates again.");
            return;
        }
        // Android 8+: this app needs "Install unknown apps" permission.
        if (Build.VERSION.SDK_INT >= 26) {
            PackageManager pm = activity.getPackageManager();
            if (!pm.canRequestPackageInstalls()) {
                new AlertDialog.Builder(activity)
                        .setTitle("Allow installing updates")
                        .setMessage("The update is downloaded. To install it, allow "
                                + "\"Install unknown apps\" for Battery Saver Shaon on the next screen, "
                                + "then come back and tap \"Install downloaded update\" in Settings.")
                        .setPositiveButton("Open settings", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                try {
                                    Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:" + activity.getPackageName()));
                                    activity.startActivity(i);
                                } catch (Exception e) {
                                    try {
                                        activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
                                    } catch (Exception ignored) {}
                                }
                            }
                        })
                        .setNegativeButton("Later", null)
                        .show();
                return;
            }
        }
        try {
            Uri uri = Uri.parse("content://com.muse.batterysaver.apkprovider/BatterySaverShaon.apk");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Exception e) {
            errorDialog(activity, "Could not open the installer.\n\n(" + e.getMessage() + ")");
        }
    }

    /** Newest version found by a check, if newer than installed and not
     *  dismissed by the user; otherwise null. Drives the Home banner. */
    public static String bannerVersion(Context c) {
        String v = Prefs.availableUpdateVersion(c);
        if (v == null || v.length() == 0) return null;
        if (compareVersions(v, currentVersion(c)) <= 0) return null;
        if (v.equals(Prefs.dismissedUpdateVersion(c))) return null;
        return v;
    }

    /** "Update now" from the Home banner: download the found release. */
    public static void downloadAvailable(final Activity activity) {
        String url = Prefs.availableUpdateUrl(activity);
        if (url == null || url.length() == 0) {
            checkManually(activity);
            return;
        }
        if (!isOnline(activity)) {
            toast(activity, "No internet connection. Connect and try again.");
            return;
        }
        downloadAndInstall(activity, url);
    }

    /** The previously downloaded update file, if it still exists. */
    public static File pendingUpdateFile(Context c) {
        String path = Prefs.pendingUpdatePath(c);
        if (path == null || path.length() == 0) return null;
        File f = new File(path);
        return f.exists() && f.length() > 0 ? f : null;
    }

    private static void errorDialog(Activity activity, String message) {
        new AlertDialog.Builder(activity)
                .setTitle("Update check")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private static void toast(final Activity activity, final String msg) {
        MAIN.post(new Runnable() {
            @Override public void run() {
                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
            }
        });
    }
}
