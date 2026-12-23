package com.muse.batterysaver;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;

/** Applies saver settings and, crucially, restores the user's originals.
 *  Originals are saved before first change so a crash/kill can be undone
 *  on next app open (see MainActivity stale-state check). */
public final class SettingsRestorer {
    private SettingsRestorer() {}

    public static synchronized void apply(Context c, int mode) {
        // General Mode = normal phone use: do not dim the screen, do not
        // enable Do Not Disturb, do not touch radios. Internet and calls
        // stay on. Undo anything a previous saver mode may have changed.
        if (mode == Prefs.MODE_GENERAL) {
            restore(c);
            return;
        }
        SharedPreferences sp = Prefs.sp(c);
        // Save originals once per activation.
        if (!sp.getBoolean("saved_originals", false)) {
            SharedPreferences.Editor e = sp.edit();
            try {
                e.putInt("orig_brightness", Settings.System.getInt(c.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, 128));
                e.putInt("orig_brightness_mode", Settings.System.getInt(c.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC));
                e.putInt("orig_timeout", Settings.System.getInt(c.getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT, 30000));
            } catch (Exception ignored) {}
            try {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) e.putInt("orig_dnd", nm.getCurrentInterruptionFilter());
            } catch (Exception ignored) {}
            try {
                e.putInt("orig_airplane", Settings.Global.getInt(c.getContentResolver(),
                        Settings.Global.AIRPLANE_MODE_ON, 0));
            } catch (Exception ignored) {}
            e.putBoolean("saved_originals", true);
            e.apply();
        }

        // Brightness + screen timeout (needs WRITE_SETTINGS special access).
        try {
            if (Settings.System.canWrite(c)) {
                Settings.System.putInt(c.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(c.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, mode == Prefs.MODE_JUST_ON ? 5 : 15);
                Settings.System.putInt(c.getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT, mode == Prefs.MODE_JUST_ON ? 15000 : 30000);
            }
        } catch (Exception ignored) {}

        // Do Not Disturb policy per mode (needs notification-policy access).
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                if (mode == Prefs.MODE_JUST_ON) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
                } else if (mode == Prefs.MODE_CALLS_IN || mode == Prefs.MODE_CALLS_IN_OUT
                        || (mode == Prefs.MODE_CUSTOM && !Prefs.internetOn(c))) {
                    // Custom + internet off (e.g. Tour/Camera): calls + alarms only.
                    // Priority: calls from anyone, no messages/events.
                    NotificationManager.Policy policy = new NotificationManager.Policy(
                            NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
                                    | NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
                            NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                            NotificationManager.Policy.PRIORITY_SENDERS_STARRED);
                    nm.setNotificationPolicy(policy);
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                } else if (mode == Prefs.MODE_INTERNET_WHITELIST
                        || (mode == Prefs.MODE_CUSTOM && Prefs.internetOn(c))) {
                    // Allow notifications; non-whitelisted apps are background-limited instead,
                    // because Android cannot allow DND bypass per-app from a normal app.
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
                }
            }
        } catch (Exception ignored) {}

        // Airplane mode can only be toggled if WRITE_SECURE_SETTINGS was granted via ADB.
        try {
            // Custom internet-off deliberately does NOT auto-enable airplane mode:
            // calls should still come; user is guided to turn data/Wi-Fi off manually.
            boolean wantAirplane = (mode == Prefs.MODE_JUST_ON);
            int current = Settings.Global.getInt(c.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON, 0);
            if ((current == 1) != wantAirplane) {
                if (Settings.Global.putInt(c.getContentResolver(),
                        Settings.Global.AIRPLANE_MODE_ON, wantAirplane ? 1 : 0)) {
                    Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
                    i.putExtra("state", wantAirplane);
                    c.sendBroadcast(i);
                }
            }
        } catch (Exception ignored) {
            // Normal APK cannot toggle airplane mode — user is guided to do it manually.
        }
    }

    /** Restore everything we may have changed. Safe to call anytime, repeatedly. */
    public static synchronized void restore(Context c) {
        SharedPreferences sp = Prefs.sp(c);
        if (!sp.getBoolean("saved_originals", false)) return;
        try {
            if (Settings.System.canWrite(c)) {
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS,
                        sp.getInt("orig_brightness", 128));
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                        sp.getInt("orig_brightness_mode", Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC));
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT,
                        sp.getInt("orig_timeout", 30000));
            }
        } catch (Exception ignored) {}
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                nm.setInterruptionFilter(sp.getInt("orig_dnd",
                        NotificationManager.INTERRUPTION_FILTER_ALL));
            }
        } catch (Exception ignored) {}
        // Restore airplane mode to its original value (only possible with ADB grant).
        try {
            int orig = sp.getInt("orig_airplane", 0);
            int current = Settings.Global.getInt(c.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON, 0);
            if (current != orig) {
                if (Settings.Global.putInt(c.getContentResolver(),
                        Settings.Global.AIRPLANE_MODE_ON, orig)) {
                    Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
                    i.putExtra("state", orig == 1);
                    c.sendBroadcast(i);
                }
            }
        } catch (Exception ignored) {}
        sp.edit().putBoolean("saved_originals", false).apply();
    }
}
