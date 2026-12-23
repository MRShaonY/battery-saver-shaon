package com.muse.batterysaver;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Foreground service while a saver mode is active.
 *  - Persistent notification with a Stop action (always an exit).
 *  - Foreground guard via UsageStatsManager polling (~1.8s, screen-on only).
 *    (Replaces the old guard, which Play Protect hard-blocks on sideload.)
 *  - Background-process limiting at most every 3 minutes (stability/battery).
 *  - Selected Apps Mode (7): only the selected 1-4 apps stay open;
 *    others are background-closed and bounced from the foreground.
 *  - General Mode (6): no saver screen; only the app currently in use runs.
 *    When an app goes to the background it is closed; internet/calls stay on.
 *  - Optional Device-Owner suspension only if user explicitly enabled it.
 *  - Restores brightness/timeout/DND/airplane on stop. No boot restart. */
public class SaverService extends Service {
    public static final String ACTION_START = "com.muse.batterysaver.START";
    public static final String ACTION_STOP = "com.muse.batterysaver.STOP";
    public static final String EXTRA_MODE = "mode";
    private static final String CHANNEL = "battery_saver";
    private static final int NOTIF_ID = 42;
    private static final long ENFORCE_INTERVAL_MS = 3 * 60 * 1000L; // throttle: 3 minutes

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;
    private boolean screenOn = true;
    private boolean receiverRegistered = false;
    private long lastGuardActionAt = 0;
    private String lastBlockedPkg = null;
    private int activeMode = Prefs.MODE_OFF;
    private String lastForegroundPkg = null; // General Mode dynamic whitelist
    private long lastGeneralSweepAt = 0;
    private static final long GENERAL_SWEEP_INTERVAL_MS = 60 * 1000L;
    private static final long GENERAL_SWITCH_SWEEP_MIN_GAP_MS = 30 * 1000L;
    private static final long GUARD_INTERVAL_MS = 1800L;
    private static final long GUARD_MIN_ACTION_GAP_MS = 2500L;

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                screenOn = false;
                handler.removeCallbacks(guard);
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                screenOn = true;
                if (running) {
                    handler.removeCallbacks(guard);
                    handler.postDelayed(guard, 800);
                }
            }
        }
    };

    /** Usage-access foreground guard: if a non-whitelisted user-facing app is
     *  in front, bring the saver screen back. Never-block list (Settings,
     *  uninstaller, launcher, keyboard, dialer, emergency, system internals)
     *  is honoured via Prefs.isForegroundAllowed, so exit/uninstall always work. */
    private final Runnable guard = new Runnable() {
        @Override public void run() {
            if (!running || !screenOn) return;
            try {
                int mode = Prefs.mode(SaverService.this);
                if (mode == Prefs.MODE_OFF) { stopSelfClean(); return; }
                if (mode == Prefs.MODE_GENERAL) {
                    generalModeTick();
                } else if (Prefs.hasUsageAccess(SaverService.this)) {
                    String pkg = Prefs.foregroundPackage(SaverService.this);
                    if (pkg != null) Prefs.recordForeground(SaverService.this, pkg);
                    if (mode == Prefs.MODE_SELECTED) {
                        selectedModeTick(pkg);
                    } else if (System.currentTimeMillis() - lastGeneralSweepAt
                            >= GENERAL_SWEEP_INTERVAL_MS) {
                        // Custom / Tour / Mode 4 / call modes: force-close
                        // non-allowed apps about once a minute while active.
                        lastGeneralSweepAt = System.currentTimeMillis();
                        limitBackgroundProcesses(mode);
                    }
                    if (pkg != null
                            && !Prefs.isForegroundAllowed(SaverService.this, mode, pkg)) {
                        long now = System.currentTimeMillis();
                        boolean sameAsLast = pkg.equals(lastBlockedPkg);
                        if (!sameAsLast || now - lastGuardActionAt >= GUARD_MIN_ACTION_GAP_MS) {
                            lastBlockedPkg = pkg;
                            lastGuardActionAt = now;
                            Intent i = new Intent(SaverService.this, SaverActivity.class);
                            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(i);
                        }
                    } else {
                        lastBlockedPkg = null;
                    }
                }
            } catch (Exception ignored) {
                // Guard must never crash the service.
            }
            if (running && screenOn) handler.postDelayed(this, GUARD_INTERVAL_MS);
        }
    };

    private final Runnable enforce = new Runnable() {
        @Override public void run() {
            if (!running) return;
            int mode = Prefs.mode(SaverService.this);
            if (mode == Prefs.MODE_OFF) { stopSelfClean(); return; }
            if (mode != Prefs.MODE_GENERAL) {
                limitBackgroundProcesses(mode);
                maybeSuspend(mode);
            }
            handler.postDelayed(this, ENFORCE_INTERVAL_MS);
        }
    };

    public static void start(Context c, int mode) {
        Intent i = new Intent(c, SaverService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_MODE, mode);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void stop(Context c) {
        Intent i = new Intent(c, SaverService.class);
        i.setAction(ACTION_STOP);
        try { c.startService(i); } catch (Exception e) {
            // Service may already be dead: restore directly so user is never stuck.
            SettingsRestorer.restore(c);
            Prefs.setMode(c, Prefs.MODE_OFF);
            unsuspendAll(c);
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(action)) {
            stopSelfClean();
            return START_NOT_STICKY;
        }
        int mode = intent != null ? intent.getIntExtra(EXTRA_MODE, Prefs.mode(this))
                : Prefs.mode(this);
        if (mode == Prefs.MODE_OFF) mode = Prefs.selectedMode(this);
        if (mode != activeMode) {
            activeMode = mode;
            lastForegroundPkg = null;
            lastGeneralSweepAt = 0;
            lastBlockedPkg = null;
        }
        Prefs.setMode(this, mode);
        createChannel();
        startForeground(NOTIF_ID, buildNotification(mode));
        SettingsRestorer.apply(this, mode);
        if (!running) {
            running = true;
            handler.post(enforce); // first pass now, then every 3 minutes
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                screenOn = pm == null || pm.isInteractive();
            } catch (Exception ignored) { screenOn = true; }
            if (!receiverRegistered) {
                try {
                    IntentFilter f = new IntentFilter();
                    f.addAction(Intent.ACTION_SCREEN_ON);
                    f.addAction(Intent.ACTION_SCREEN_OFF);
                    registerReceiver(screenReceiver, f);
                    receiverRegistered = true;
                } catch (Exception ignored) {}
            }
            if (screenOn) handler.postDelayed(guard, 1200);
        } else if (screenOn) {
            // Already running (mode may have changed): make sure guard ticks.
            handler.removeCallbacks(guard);
            handler.postDelayed(guard, 800);
        }
        return START_NOT_STICKY; // never auto-restart after kill/reboot
    }

    @Override public void onDestroy() {
        running = false;
        handler.removeCallbacks(enforce);
        handler.removeCallbacks(guard);
        unregisterScreenReceiver();
        super.onDestroy();
    }

    private void unregisterScreenReceiver() {
        if (receiverRegistered) {
            try { unregisterReceiver(screenReceiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        // User swiped app away: restore settings so nothing stays changed.
        stopSelfClean();
        super.onTaskRemoved(rootIntent);
    }

    private void stopSelfClean() {
        running = false;
        activeMode = Prefs.MODE_OFF;
        lastForegroundPkg = null;
        handler.removeCallbacks(enforce);
        handler.removeCallbacks(guard);
        unregisterScreenReceiver();
        unsuspendAll(this);
        SettingsRestorer.restore(this);
        Prefs.setMode(this, Prefs.MODE_OFF);
        try { stopForeground(true); } catch (Exception ignored) {}
        stopSelf();
    }

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Battery Saver Shaon",
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Shown while a saver mode is on; you can stop it from here.");
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification(int mode) {
        // General Mode has no saver screen: tapping opens the app itself.
        Intent open = new Intent(this,
                mode == Prefs.MODE_GENERAL ? MainActivity.class : SaverActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, SaverService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 2, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle("Battery Saver Shaon is on")
                .setContentText((ForceClose.isReady(this)
                        ? "Force-close ON (Shizuku). " : "Force-close needs Shizuku setup. ")
                        + (mode == Prefs.MODE_GENERAL
                        ? "General Mode: only the app you use runs - tap Stop to turn off"
                        : mode == Prefs.MODE_SELECTED
                        ? "Selected Apps Mode: only your chosen apps stay open - tap Stop to turn off"
                        : Prefs.modeName(mode) + " - tap Stop to turn off"))
                .setContentIntent(openPi)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi).build());
        return b.build();
    }

    /** General Mode tick (screen-on, ~1.8s): the app currently in front is
     *  the only allowed app. As soon as the foreground changes, the app
     *  that went to the background is closed, and other background user
     *  apps are swept (on switch, throttled, and every ~60s). Internet and
     *  calls are untouched; never-block packages are never closed. */
    private void generalModeTick() {
        if (!Prefs.hasUsageAccess(this)) return; // prompted in UI; limited without it
        String pkg = Prefs.foregroundPackage(this);
        if (pkg == null) return;
        Prefs.recordForeground(this, pkg);
        long now = System.currentTimeMillis();
        if (!pkg.equals(lastForegroundPkg)) {
            String previous = lastForegroundPkg;
            lastForegroundPkg = pkg;
            if (previous != null && !previous.equals(pkg)) {
                // Previous app just went to the background: close it now.
                killGeneral(previous, pkg);
            }
            if (now - lastGeneralSweepAt >= GENERAL_SWITCH_SWEEP_MIN_GAP_MS) {
                sweepGeneral(pkg, now);
            }
        } else if (now - lastGeneralSweepAt >= GENERAL_SWEEP_INTERVAL_MS) {
            sweepGeneral(pkg, now);
        }
    }

    private void killGeneral(String pkg, String foregroundPkg) {
        try {
            if (!Prefs.isKillableGeneral(this, pkg, foregroundPkg)) return;
            java.util.List<String> one = new ArrayList<String>();
            one.add(pkg);
            ForceClose.closeApps(this, one);
        } catch (Exception ignored) {}
    }

    private void sweepGeneral(String foregroundPkg, long now) {
        lastGeneralSweepAt = now;
        try {
            java.util.List<String> toClose = new ArrayList<String>();
            for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                if (Prefs.isKillableGeneral(this, ai.packageName, foregroundPkg)) {
                    toClose.add(ai.packageName);
                }
            }
            ForceClose.closeApps(this, toClose);
        } catch (Exception ignored) {}
    }

    /** Selected Apps Mode tick: when the foreground app changes, close the
     *  previous app at once if it is not selected; sweep all non-selected
     *  user apps on switch (throttled) and every ~60s. Selected apps keep
     *  running in foreground and background; calls/internet stay on. */
    private void selectedModeTick(String pkg) {
        long now = System.currentTimeMillis();
        if (pkg != null && !pkg.equals(lastForegroundPkg)) {
            String previous = lastForegroundPkg;
            lastForegroundPkg = pkg;
            if (previous != null && Prefs.isKillableSelected(this, previous)) {
                java.util.List<String> one = new ArrayList<String>();
                one.add(previous);
                ForceClose.closeApps(this, one);
            }
            if (now - lastGeneralSweepAt >= GENERAL_SWITCH_SWEEP_MIN_GAP_MS) {
                sweepSelected(now);
            }
        } else if (now - lastGeneralSweepAt >= GENERAL_SWEEP_INTERVAL_MS) {
            sweepSelected(now);
        }
    }

    private void sweepSelected(long now) {
        lastGeneralSweepAt = now;
        try {
            java.util.List<String> toClose = new ArrayList<String>();
            for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                if (Prefs.isKillableSelected(this, ai.packageName)) {
                    toClose.add(ai.packageName);
                }
            }
            ForceClose.closeApps(this, toClose);
        } catch (Exception ignored) {}
    }

    /** Force-close every non-allowed app for this mode. With Shizuku ready
     *  this is a real `am force-stop`; without it, the weak Android
     *  fallback is used and the UI says force-close needs Shizuku. */
    private void limitBackgroundProcesses(int mode) {
        try {
            java.util.List<String> toClose = new ArrayList<String>();
            for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                boolean killable = mode == Prefs.MODE_SELECTED
                        ? Prefs.isKillableSelected(this, ai.packageName)
                        : Prefs.isKillable(this, mode, ai.packageName);
                if (killable) toClose.add(ai.packageName);
            }
            ForceClose.closeApps(this, toClose);
        } catch (Exception ignored) {}
    }

    // ---- Optional Device Owner suspension (off by default, explicit opt-in) ----
    private void maybeSuspend(int mode) {
        try {
            if (!Prefs.deviceOwnerSuspensionEnabled(this)) return;
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            if (dpm == null || !dpm.isDeviceOwnerApp(getPackageName())) return;
            ComponentName admin = new ComponentName(this, AdminReceiver.class);
            List<String> toSuspend = new ArrayList<String>();
            for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                if (Prefs.isKillable(this, mode, ai.packageName)) toSuspend.add(ai.packageName);
            }
            if (!toSuspend.isEmpty()) {
                String[] failed = dpm.setPackagesSuspended(admin,
                        toSuspend.toArray(new String[0]), true);
                Set<String> suspended = new HashSet<String>(toSuspend);
                if (failed != null) for (String f : failed) suspended.remove(f);
                Set<String> prev = new HashSet<String>(Prefs.sp(this)
                        .getStringSet("suspended", new HashSet<String>()));
                prev.addAll(suspended);
                Prefs.sp(this).edit().putStringSet("suspended", prev).apply();
            }
        } catch (Exception ignored) {}
    }

    public static void unsuspendAll(Context c) {
        try {
            Set<String> suspended = Prefs.sp(c).getStringSet("suspended", new HashSet<String>());
            if (suspended == null || suspended.isEmpty()) return;
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(DEVICE_POLICY_SERVICE);
            if (dpm != null && dpm.isDeviceOwnerApp(c.getPackageName())) {
                ComponentName admin = new ComponentName(c, AdminReceiver.class);
                dpm.setPackagesSuspended(admin, suspended.toArray(new String[0]), false);
            }
            Prefs.sp(c).edit().remove("suspended").apply();
        } catch (Exception ignored) {}
    }
}
