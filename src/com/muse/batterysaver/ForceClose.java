package com.muse.batterysaver;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/** Real force-close engine.
 *
 *  Android's killBackgroundProcesses() is effectively a no-op for other
 *  apps on modern Android (it cannot stop a running app). Truly closing
 *  another app ("am force-stop") needs privileged authority: root, a
 *  Device Owner, or shell privileges via Shizuku (no root / no PC needed,
 *  started through Wireless debugging).
 *
 *  When Shizuku is installed, running and has granted this app permission,
 *  enforcement runs `am force-stop <pkg>` through a Shizuku remote shell
 *  process. Without Shizuku we fall back to killBackgroundProcesses()
 *  (weak) and the UI says so honestly. The app installs and runs fine
 *  either way; nothing here can crash the caller. */
public final class ForceClose {
    private static final String TAG = "ForceClose";
    public static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    public static final int REQUEST_CODE = 1001;

    public static final int STATUS_NOT_INSTALLED = 0;
    public static final int STATUS_NOT_RUNNING = 1;
    public static final int STATUS_NO_PERMISSION = 2;
    public static final int STATUS_READY = 3;

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static volatile boolean listenersRegistered = false;

    private ForceClose() {}

    public interface StatusListener { void onShizukuStatusChanged(); }
    private static volatile StatusListener statusListener;

    public static void setStatusListener(StatusListener l) {
        statusListener = l;
        registerListeners();
    }

    private static void notifyStatus() {
        StatusListener l = statusListener;
        if (l != null) {
            try { l.onShizukuStatusChanged(); } catch (Exception ignored) {}
        }
    }

    private static synchronized void registerListeners() {
        if (listenersRegistered) return;
        listenersRegistered = true;
        try {
            Shizuku.addBinderReceivedListenerSticky(
                    new Shizuku.OnBinderReceivedListener() {
                        @Override public void onBinderReceived() { notifyStatus(); }
                    });
            Shizuku.addBinderDeadListener(new Shizuku.OnBinderDeadListener() {
                @Override public void onBinderDead() { notifyStatus(); }
            });
            Shizuku.addRequestPermissionResultListener(
                    new Shizuku.OnRequestPermissionResultListener() {
                        @Override public void onRequestPermissionResult(
                                int requestCode, int grantResult) {
                            notifyStatus();
                        }
                    });
        } catch (Throwable ignored) {
            // Shizuku classes are bundled; this must never break the app.
        }
    }

    public static boolean isShizukuInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(SHIZUKU_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public static int status(Context c) {
        registerListeners();
        if (!isShizukuInstalled(c)) return STATUS_NOT_INSTALLED;
        try {
            if (!Shizuku.pingBinder()) return STATUS_NOT_RUNNING;
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return STATUS_NO_PERMISSION;
            }
            return STATUS_READY;
        } catch (Throwable t) {
            return STATUS_NOT_RUNNING;
        }
    }

    public static boolean isReady(Context c) {
        return status(c) == STATUS_READY;
    }

    public static String statusText(Context c) {
        switch (status(c)) {
            case STATUS_READY:
                return "Ready - real force-close is ON (am force-stop via Shizuku).";
            case STATUS_NO_PERMISSION:
                return "Shizuku is running, but permission is not granted to "
                        + "Battery Saver Shaon yet. Tap \"Grant Shizuku permission\".";
            case STATUS_NOT_RUNNING:
                return "Shizuku is installed but not running. Open Shizuku and start "
                        + "it via Wireless debugging (see Setup guide). It must be "
                        + "restarted after every phone reboot.";
            default:
                return "Shizuku is not installed. Without it Android does not let "
                        + "this app truly force-close other apps. Install Shizuku "
                        + "(free, no root, no PC) for real force-close.";
        }
    }

    /** Ask Shizuku for permission. Returns false if Shizuku is not running. */
    public static boolean requestPermission(Context c) {
        registerListeners();
        try {
            if (!Shizuku.pingBinder()) return false;
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                notifyStatus();
                return true;
            }
            Shizuku.requestPermission(REQUEST_CODE);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean validPackage(String pkg) {
        if (pkg == null || pkg.length() == 0 || pkg.length() > 200) return false;
        for (int i = 0; i < pkg.length(); i++) {
            char ch = pkg.charAt(i);
            boolean ok = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '.' || ch == '_';
            if (!ok) return false;
        }
        return pkg.indexOf('.') > 0;
    }

    /** Close the given packages (already filtered by the never-block rules
     *  in Prefs). Uses Shizuku `am force-stop` when ready, otherwise the
     *  weak killBackgroundProcesses fallback. Runs off the main thread,
     *  batches shell commands, records diagnostics. Never throws. */
    public static void closeApps(final Context context, Collection<String> packages) {
        if (packages == null || packages.isEmpty()) return;
        final Context c = context.getApplicationContext();
        final List<String> pkgs = new ArrayList<String>(
                new LinkedHashSet<String>(packages));
        // Final safety net: never close never-block / own / Shizuku packages,
        // whatever the caller computed.
        pkgs.removeAll(Prefs.neverBlockPackages(c));
        pkgs.remove(c.getPackageName());
        pkgs.remove(SHIZUKU_PKG);
        final List<String> valid = new ArrayList<String>();
        for (String p : pkgs) if (validPackage(p)) valid.add(p);
        if (valid.isEmpty()) return;

        EXEC.execute(new Runnable() {
            @Override public void run() {
                boolean viaShizuku = false;
                if (isReady(c)) {
                    viaShizuku = forceStopViaShizuku(valid);
                }
                if (!viaShizuku) {
                    try {
                        ActivityManager am = (ActivityManager)
                                c.getSystemService(Context.ACTIVITY_SERVICE);
                        if (am != null) {
                            for (String p : valid) {
                                try { am.killBackgroundProcesses(p); }
                                catch (Exception ignored) {}
                            }
                        }
                    } catch (Exception ignored) {}
                }
                Prefs.recordForceClosed(c, valid, viaShizuku);
                Log.i(TAG, (viaShizuku ? "force-stop " : "killBackground (fallback) ")
                        + valid);
            }
        });
    }

    /** Run `am force-stop` for each package in one Shizuku shell process.
     *  Shizuku.newProcess is private in the API, so it is called by
     *  reflection (the standard approach for shell commands via Shizuku). */
    private static boolean forceStopViaShizuku(List<String> pkgs) {
        Process process = null;
        try {
            StringBuilder cmd = new StringBuilder();
            for (String p : pkgs) {
                if (cmd.length() > 0) cmd.append("; ");
                cmd.append("am force-stop ").append(p);
            }
            Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Object result = m.invoke(null,
                    new String[]{"sh", "-c", cmd.toString()}, null, null);
            if (!(result instanceof Process)) return false;
            process = (Process) result;
            // Drain output so the shell never blocks on a full pipe.
            drain(process.getInputStream());
            drain(process.getErrorStream());
            boolean finished;
            try {
                finished = process.waitFor(15, TimeUnit.SECONDS);
            } catch (NoSuchMethodError e) {
                finished = process.waitFor() == 0;
            }
            if (!finished) {
                try { process.destroy(); } catch (Exception ignored) {}
                return false;
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Shizuku force-stop failed: " + t);
            if (process != null) {
                try { process.destroy(); } catch (Exception ignored) {}
            }
            return false;
        }
    }

    private static void drain(final java.io.InputStream in) {
        if (in == null) return;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] buf = new byte[4096];
                    while (in.read(buf) > 0) { /* discard */ }
                } catch (Exception ignored) {}
            }
        });
        t.setDaemon(true);
        t.start();
    }
}
