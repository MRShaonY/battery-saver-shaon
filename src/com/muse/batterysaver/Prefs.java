package com.muse.batterysaver;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.os.Process;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.telecom.TelecomManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shared state + safety allow-list logic. Safety first: Settings, uninstaller,
 *  launcher, keyboard, dialer/telecom, System UI and this app are NEVER blocked. */
public final class Prefs {
    public static final int MODE_OFF = 0;
    public static final int MODE_JUST_ON = 1;
    public static final int MODE_CALLS_IN = 2;
    public static final int MODE_CALLS_IN_OUT = 3;
    public static final int MODE_INTERNET_WHITELIST = 4;
    public static final int MODE_CUSTOM = 5; // user-chosen apps only
    public static final int MODE_GENERAL = 6; // one app at a time (current app only)
    public static final int MODE_SELECTED = 7; // user-selected 1-4 apps stay open, rest closed
    public static final int MAX_SELECTED_APPS = 4;

    // Well-known packages for presets (matched against installed apps; absent ones ignored).
    public static final String PKG_SAMSUNG_CAMERA = "com.sec.android.app.camera";
    public static final String PKG_SAMSUNG_GALLERY = "com.sec.android.gallery3d";
    public static final String PKG_WHATSAPP = "com.whatsapp";

    private static final String FILE = "battery_saver";
    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int mode(Context c) { return sp(c).getInt("mode", MODE_OFF); }
    public static void setMode(Context c, int mode) { sp(c).edit().putInt("mode", mode).apply(); }
    public static int selectedMode(Context c) { return sp(c).getInt("selected_mode", MODE_JUST_ON); }
    public static void setSelectedMode(Context c, int mode) { sp(c).edit().putInt("selected_mode", mode).apply(); }

    public static Set<String> whitelist(Context c) {
        return new HashSet<String>(sp(c).getStringSet("whitelist", new HashSet<String>()));
    }
    public static void setWhitelist(Context c, Set<String> pkgs) {
        sp(c).edit().putStringSet("whitelist", new HashSet<String>(pkgs)).apply();
    }

    /** Apps chosen for Selected Apps Mode: a separate set from the Custom /
     *  Mode 4 whitelist, capped at MAX_SELECTED_APPS. Keeping it separate
     *  means an older Custom selection of more than 4 apps is never broken.
     *  First use seeds it from the existing whitelist (first 4, sorted for
     *  determinism); the Custom whitelist itself is left untouched. */
    public static Set<String> selectedApps(Context c) {
        SharedPreferences prefs = sp(c);
        if (!prefs.contains("selected_apps")) {
            List<String> seed = new ArrayList<String>(whitelist(c));
            Collections.sort(seed);
            if (seed.size() > MAX_SELECTED_APPS) {
                seed = seed.subList(0, MAX_SELECTED_APPS);
            }
            Set<String> seeded = new HashSet<String>(seed);
            prefs.edit().putStringSet("selected_apps", seeded).apply();
            return seeded;
        }
        Set<String> v = new HashSet<String>(
                prefs.getStringSet("selected_apps", new HashSet<String>()));
        if (v.size() > MAX_SELECTED_APPS) { // defensive clamp
            List<String> sorted = new ArrayList<String>(v);
            Collections.sort(sorted);
            v = new HashSet<String>(sorted.subList(0, MAX_SELECTED_APPS));
            prefs.edit().putStringSet("selected_apps", v).apply();
        }
        return v;
    }
    public static void setSelectedApps(Context c, Set<String> pkgs) {
        List<String> sorted = new ArrayList<String>(pkgs);
        Collections.sort(sorted);
        if (sorted.size() > MAX_SELECTED_APPS) {
            sorted = sorted.subList(0, MAX_SELECTED_APPS);
        }
        sp(c).edit().putStringSet("selected_apps",
                new HashSet<String>(sorted)).apply();
    }

    /** The allowed-app set that applies in this mode (empty if none). */
    public static Set<String> allowedApps(Context c, int mode) {
        if (mode == MODE_SELECTED) return selectedApps(c);
        if (mode == MODE_INTERNET_WHITELIST || mode == MODE_CUSTOM) return whitelist(c);
        return new HashSet<String>();
    }

    /** Internet choice for custom/preset sessions (separate from app choice). */
    public static boolean internetOn(Context c) { return sp(c).getBoolean("internet_on", true); }
    public static void setInternetOn(Context c, boolean v) {
        sp(c).edit().putBoolean("internet_on", v).apply();
    }

    /** Last applied preset name, for display only. Old preset names are migrated. */
    public static String presetName(Context c) {
        String v = sp(c).getString("preset_name", "");
        if (v == null) return "";
        // Migrate preset names saved by the old Bengali UI (v1.3) to English,
        // matched by code points so no Bengali text remains in the app.
        if (v.indexOf(0x099F) >= 0) return "Tour \u2014 Camera only";
        if (v.contains("WhatsApp") && v.length() > 8) return "WhatsApp only";
        if (v.indexOf(0x0995) >= 0 && v.indexOf(0x09AE) >= 0) return "Calls + Camera";
        if (v.indexOf(0x09A8) >= 0) return "Custom choice";
        return v;
    }
    public static void setPresetName(Context c, String v) {
        sp(c).edit().putString("preset_name", v == null ? "" : v).apply();
    }

    /** GitHub repository slug "owner/repo" for in-app updates (public repo, no token).
     *  Default preset so updates work out of the box; a value the user saved in
     *  Settings > Updates always wins over this default. */
    public static final String DEFAULT_GITHUB_REPO = "MRShaonY/battery-saver-shaon";
    public static String githubRepo(Context c) {
        return sp(c).getString("github_repo", DEFAULT_GITHUB_REPO);
    }
    public static void setGithubRepo(Context c, String v) {
        sp(c).edit().putString("github_repo", v == null ? "" : v.trim()).apply();
    }
    public static long lastUpdateCheck(Context c) { return sp(c).getLong("last_update_check", 0L); }
    public static void setLastUpdateCheck(Context c, long t) {
        sp(c).edit().putLong("last_update_check", t).apply();
    }
    public static String pendingUpdatePath(Context c) { return sp(c).getString("pending_update_path", ""); }
    // Update banner (v1.10): newest version found by auto/manual check,
    // persisted so the Home banner survives restarts; dismissible per version.
    public static String availableUpdateVersion(Context c) { return sp(c).getString("available_update_version", ""); }
    public static String availableUpdateUrl(Context c) { return sp(c).getString("available_update_url", ""); }
    public static long availableUpdateSize(Context c) { return sp(c).getLong("available_update_size", -1L); }
    public static void setAvailableUpdate(Context c, String version, String url, long size) {
        sp(c).edit().putString("available_update_version", version)
                .putString("available_update_url", url)
                .putLong("available_update_size", size).apply();
    }
    public static void clearAvailableUpdate(Context c) {
        sp(c).edit().remove("available_update_version").remove("available_update_url")
                .remove("available_update_size").apply();
    }
    public static String dismissedUpdateVersion(Context c) { return sp(c).getString("dismissed_update_version", ""); }
    public static void setDismissedUpdateVersion(Context c, String v) {
        sp(c).edit().putString("dismissed_update_version", v).apply();
    }
    public static void setPendingUpdatePath(Context c, String v) {
        sp(c).edit().putString("pending_update_path", v == null ? "" : v).apply();
    }

    /** Does a user-chosen allowed-app set apply in this mode? */
    public static boolean whitelistApplies(int mode) {
        return mode == MODE_INTERNET_WHITELIST || mode == MODE_CUSTOM
                || mode == MODE_SELECTED;
    }

    public static boolean deviceOwnerSuspensionEnabled(Context c) {
        return sp(c).getBoolean("do_suspension", false); // strictly opt-in, default OFF
    }
    public static void setDeviceOwnerSuspensionEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("do_suspension", v).apply();
    }

    public static String modeName(int mode) {
        switch (mode) {
            case MODE_JUST_ON: return "Mode 1: Just ON \u2014 nothing runs";
            case MODE_CALLS_IN: return "Mode 2: Incoming calls only";
            case MODE_CALLS_IN_OUT: return "Mode 3: Calls in & out only";
            case MODE_INTERNET_WHITELIST: return "Mode 4: Internet + chosen apps";
            case MODE_CUSTOM: return "Custom: only your chosen apps";
            case MODE_GENERAL: return "General Mode \u2014 One app at a time";
            case MODE_SELECTED: return "Selected Apps Mode";
            default: return "Off";
        }
    }

    public static String modeShortName(int mode) {
        switch (mode) {
            case MODE_JUST_ON: return "Just ON";
            case MODE_CALLS_IN: return "Incoming calls";
            case MODE_CALLS_IN_OUT: return "Calls in & out";
            case MODE_INTERNET_WHITELIST: return "Internet + apps";
            case MODE_CUSTOM: return "Custom";
            case MODE_GENERAL: return "General";
            case MODE_SELECTED: return "Selected Apps";
            default: return "Off";
        }
    }

    public static String modeDescription(int mode) {
        switch (mode) {
            case MODE_JUST_ON:
                return "Phone stays on, nothing else runs. Black screen, minimum brightness, "
                    + "complete silence (Do Not Disturb), other apps are blocked and background "
                    + "processes are limited. For the deepest saving, also turn on Samsung Maximum "
                    + "power saving and Airplane mode. Emergency calls always work, but alarms will not ring.";
            case MODE_CALLS_IN:
                return "Network stays on and incoming calls come through. Everything else stays quiet and limited.";
            case MODE_CALLS_IN_OUT:
                return "Calls come in and go out through the dialer. No other apps run.";
            case MODE_INTERNET_WHITELIST:
                return "Internet stays on. Only the apps you choose (for example WhatsApp, not Facebook) "
                    + "can open and run in the background; the rest are limited.";
            case MODE_CUSTOM:
                return "You decide which one or two apps may run \u2014 for example only the Camera on a tour, "
                    + "everything else off. Pick a preset or tick apps yourself, and choose separately "
                    + "whether the internet stays on.";
            case MODE_SELECTED:
                return "Choose 2-4 apps to keep open. Everything else stays closed. "
                    + "Your selected apps can run in the foreground and background with "
                    + "the internet on; basic calls always work. Other apps are force-closed "
                    + "in the background and cannot be opened. Needs Usage access.";
            case MODE_GENERAL:
                return "Only the app you are using runs. When you leave an app, it is closed. "
                    + "Internet and calls stay on. Use the phone normally - no black saver "
                    + "screen. Warning: music, navigation and downloads running in the "
                    + "background will stop when you switch apps. Needs Usage access.";
            default: return "";
        }
    }

    private static volatile Set<String> neverBlockCache = null;

    /** Packages that must NEVER be blocked/killed/suspended — exit & uninstall safety. */
    public static Set<String> neverBlockPackages(Context c) {
        Set<String> cached = neverBlockCache;
        if (cached != null) return cached;
        Set<String> s = new HashSet<String>();
        s.add(c.getPackageName());
        s.add("com.android.settings");
        s.add("com.samsung.android.settings"); // harmless if absent
        s.add("com.android.systemui");
        s.add("com.android.packageinstaller");
        s.add("com.google.android.packageinstaller");
        s.add("com.samsung.android.packageinstaller");
        s.add("com.android.permissioncontroller");
        s.add("com.google.android.permissioncontroller");
        s.add("com.samsung.android.permissioncontroller");
        s.add("com.android.server.telecom");
        s.add("com.android.phone");
        s.add("com.samsung.android.incallui");
        s.add("com.android.emergency");
        s.add("com.google.android.apps.emergencyassist");
        // Default launcher
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = c.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) s.add(ri.activityInfo.packageName);
        } catch (Exception ignored) {}
        s.add("com.sec.android.app.launcher"); // Samsung One UI Home
        // Default dialer
        try {
            TelecomManager tm = (TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
            if (tm != null && tm.getDefaultDialerPackage() != null) s.add(tm.getDefaultDialerPackage());
        } catch (Exception ignored) {}
        s.add("com.samsung.android.dialer");
        s.add("com.google.android.dialer");
        s.add("com.android.dialer");
        // Default keyboard
        try {
            String ime = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime != null) {
                ComponentName cn = ComponentName.unflattenFromString(ime);
                if (cn != null) s.add(cn.getPackageName());
            }
        } catch (Exception ignored) {}
        s.add("com.samsung.android.honeyboard");
        s.add(ForceClose.SHIZUKU_PKG); // never close the force-close engine itself
        neverBlockCache = s;
        return s;
    }

    /** Has the user granted Usage access (special access in Settings)?
     *  This replaces the old guard, which caused Play Protect
     *  to hard-block sideloaded installs. */
    public static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int r = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), c.getPackageName());
            return r == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    /** Current foreground package via UsageStatsManager, or null if unknown
     *  / Usage access not granted. Events first (accurate), usage-stats
     *  last-used as fallback for apps in the foreground a long time. */
    public static String foregroundPackage(Context c) {
        try {
            UsageStatsManager usm = (UsageStatsManager)
                    c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;
            long now = System.currentTimeMillis();
            String latest = null;
            long latestAt = 0;
            UsageEvents events = usm.queryEvents(now - 15 * 60 * 1000L, now);
            if (events != null) {
                UsageEvents.Event e = new UsageEvents.Event();
                while (events.hasNextEvent()) {
                    events.getNextEvent(e);
                    if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
                            && e.getPackageName() != null
                            && e.getTimeStamp() >= latestAt) {
                        latestAt = e.getTimeStamp();
                        latest = e.getPackageName();
                    }
                }
            }
            if (latest != null) return latest;
            java.util.List<UsageStats> stats = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY, now - 24 * 3600 * 1000L, now);
            if (stats != null) {
                long best = 0;
                for (UsageStats s : stats) {
                    if (s.getLastTimeUsed() > best && s.getPackageName() != null) {
                        best = s.getLastTimeUsed();
                        latest = s.getPackageName();
                    }
                }
            }
            return latest;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isSystemApp(Context c, String pkg) {
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            return (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
        } catch (Exception e) {
            return true; // unknown -> treat as system, never touch
        }
    }

    /** Components the Samsung Camera needs for capture/review. Allowed in the
     *  foreground only when Camera itself is whitelisted, so the camera flow
     *  (thumbnail -> review) is not broken by the guard. Never killed. */
    public static boolean isCameraCompanion(String pkg) {
        return PKG_SAMSUNG_GALLERY.equals(pkg)
                || "com.samsung.android.gallery3d".equals(pkg)
                || "com.android.providers.media.module".equals(pkg)
                || "com.google.android.providers.media.module".equals(pkg)
                || "com.samsung.android.providers.media".equals(pkg)
                || "com.google.android.photopicker".equals(pkg)
                || "com.android.photopicker".equals(pkg)
                || "com.android.documentsui".equals(pkg)
                || "com.google.android.documentsui".equals(pkg);
    }

    private static volatile Set<String> launcherPkgsCache = null;

    /** Packages with a launcher icon (user-facing apps, incl. system ones like Camera). */
    public static Set<String> launcherPackages(Context c) {
        Set<String> cached = launcherPkgsCache;
        if (cached != null) return cached;
        Set<String> s = new HashSet<String>();
        try {
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : c.getPackageManager().queryIntentActivities(main, 0)) {
                if (ri.activityInfo != null) s.add(ri.activityInfo.packageName);
            }
        } catch (Exception ignored) {}
        launcherPkgsCache = s;
        return s;
    }

    /** May this package be in the foreground while {@code mode} is active? */
    public static boolean isForegroundAllowed(Context c, int mode, String pkg) {
        if (pkg == null || mode == MODE_OFF) return true;
        // General Mode never blocks the foreground: whichever app the user
        // opens is the one allowed app; the rest are closed in background.
        if (mode == MODE_GENERAL) return true;
        if (neverBlockPackages(c).contains(pkg)) return true;
        Set<String> white = allowedApps(c, mode);
        if (whitelistApplies(mode) && white.contains(pkg)) return true;
        // Camera capture/review flow must not break when a camera is allowed.
        if (whitelistApplies(mode) && isCameraCompanion(pkg)) {
            for (String allowed : white) if (isCameraPackage(allowed)) return true;
        }
        if (isSystemApp(c, pkg)) {
            // Stability: never fight non-user-facing system components.
            // But user-facing system apps (Camera, Gallery, Messages...) follow
            // the same rule as other apps, so "only Camera" really means only Camera.
            return !launcherPackages(c).contains(pkg);
        }
        return false;
    }

    /** May we kill/suspend this package's background process? Conservative. */
    public static boolean isKillable(Context c, int mode, String pkg) {
        if (pkg == null || mode == MODE_OFF) return false;
        if (neverBlockPackages(c).contains(pkg)) return false;
        if (isSystemApp(c, pkg)) return false;
        // Exclude Samsung / Google core services even if flagged as user apps.
        if (pkg.startsWith("com.samsung.") || pkg.startsWith("com.sec.")
                || pkg.startsWith("com.android.") || pkg.equals("com.google.android.gms")
                || pkg.equals("com.google.android.gsf")) return false;
        if (whitelistApplies(mode) && allowedApps(c, mode).contains(pkg)) return false;
        return true;
    }

    /** Is this a camera app? Its companions (Gallery/media/photo picker)
     *  must not be closed while the camera is in use. */
    public static boolean isCameraPackage(String pkg) {
        if (pkg == null) return false;
        return PKG_SAMSUNG_CAMERA.equals(pkg)
                || "com.google.android.GoogleCamera".equals(pkg)
                || "com.android.camera".equals(pkg)
                || "com.android.camera2".equals(pkg)
                || pkg.toLowerCase().contains("camera");
    }

    /** General Mode: may we close this package's background process while
     *  {@code foregroundPkg} is the app the user is currently using?
     *  Dynamic whitelist = current foreground app only. Never-block list,
     *  keyboard, dialer/telecom, launcher, Settings, installer, System UI,
     *  emergency and core system services are never closed. Pure system
     *  apps are left alone for stability; user apps and updated system
     *  user-facing apps (e.g. Chrome, YouTube) can be closed. */
    public static boolean isKillableGeneral(Context c, String pkg, String foregroundPkg) {
        if (pkg == null) return false;
        if (pkg.equals(foregroundPkg)) return false; // the app in use stays
        if (neverBlockPackages(c).contains(pkg)) return false;
        if (isCameraPackage(foregroundPkg) && isCameraCompanion(pkg)) return false;
        // Exclude Samsung / Google / Android core services.
        if (pkg.startsWith("com.samsung.") || pkg.startsWith("com.sec.")
                || pkg.startsWith("com.android.") || pkg.equals("com.google.android.gms")
                || pkg.equals("com.google.android.gsf")) return false;
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean updatedSystem =
                    (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            if (system && !updatedSystem) return false; // stability: leave system apps
            if (system && updatedSystem && !launcherPackages(c).contains(pkg)) return false;
        } catch (Exception e) {
            return false; // unknown -> never touch
        }
        return true;
    }

    /** Selected Apps Mode: may we close this package's background process?
     *  Only the selected 1-4 apps (plus never-block / calls / core system)
     *  stay open; every other user app is closed. Like General Mode, pure
     *  system apps are left alone for stability, while user apps and
     *  updated system user-facing apps (e.g. Chrome, YouTube) are closed.
     *  Camera companions are spared when a camera app is selected. */
    public static boolean isKillableSelected(Context c, String pkg) {
        if (pkg == null) return false;
        Set<String> selected = selectedApps(c);
        if (selected.contains(pkg)) return false; // chosen apps stay open
        if (neverBlockPackages(c).contains(pkg)) return false;
        if (isCameraCompanion(pkg)) {
            for (String allowed : selected) if (isCameraPackage(allowed)) return false;
        }
        if (pkg.startsWith("com.samsung.") || pkg.startsWith("com.sec.")
                || pkg.startsWith("com.android.") || pkg.equals("com.google.android.gms")
                || pkg.equals("com.google.android.gsf")) return false;
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean updatedSystem =
                    (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            if (system && !updatedSystem) return false;
            if (system && updatedSystem && !launcherPackages(c).contains(pkg)) return false;
        } catch (Exception e) {
            return false; // unknown -> never touch
        }
        return true;
    }

    // ---- Diagnostics (shown in Settings so the user can verify) ----
    public static void recordForeground(Context c, String pkg) {
        if (pkg == null) return;
        String prev = sp(c).getString("diag_foreground", "");
        if (!pkg.equals(prev)) {
            sp(c).edit().putString("diag_foreground", pkg)
                    .putLong("diag_foreground_at", System.currentTimeMillis()).apply();
        }
    }
    public static String lastForeground(Context c) {
        return sp(c).getString("diag_foreground", "");
    }
    public static long lastForegroundAt(Context c) {
        return sp(c).getLong("diag_foreground_at", 0L);
    }
    public static void recordForceClosed(Context c, java.util.List<String> pkgs,
                                         boolean viaShizuku) {
        if (pkgs == null || pkgs.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (String pkg : pkgs) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(pkg);
            if (sb.length() > 400) { sb.append(" ..."); break; }
        }
        sp(c).edit().putString("diag_closed", sb.toString())
                .putLong("diag_closed_at", System.currentTimeMillis())
                .putBoolean("diag_closed_shizuku", viaShizuku)
                .putInt("diag_closed_count", pkgs.size()).apply();
    }
    public static String lastForceClosed(Context c) {
        return sp(c).getString("diag_closed", "");
    }
    public static long lastForceClosedAt(Context c) {
        return sp(c).getLong("diag_closed_at", 0L);
    }
    public static boolean lastForceClosedViaShizuku(Context c) {
        return sp(c).getBoolean("diag_closed_shizuku", false);
    }
    public static int lastForceClosedCount(Context c) {
        return sp(c).getInt("diag_closed_count", 0);
    }

    public static boolean isServiceRunning(Context c) {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return false;
            for (ActivityManager.RunningServiceInfo r : am.getRunningServices(Integer.MAX_VALUE)) {
                if (r.service != null && SaverService.class.getName().equals(r.service.getClassName())
                        && c.getPackageName().equals(r.service.getPackageName())) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }
}
