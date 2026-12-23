package com.muse.batterysaver;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Minimal black low-power screen: large clock, battery %, mode,
 *  allowed-app pill buttons only. Exit always available:
 *  press-and-hold the exit button ~3 seconds, then confirm. No PIN. */
public class SaverActivity extends Activity {
    private static final int CARD = Color.rgb(16, 22, 18);
    private static final int STROKE = Color.rgb(38, 56, 44);
    private static final int ACCENT = Color.rgb(52, 211, 130);
    private static final int SUB = Color.rgb(168, 190, 175);
    private static final int WARN = Color.rgb(238, 205, 150);

    private TextView clockView;
    private TextView batteryView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { updateClockBattery(); handler.postDelayed(this, 30000); }
    };
    private Runnable exitRunnable;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable rounded(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(999));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Do NOT keep screen on: short screen timeout is part of saving battery.
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.04f; // dim, but exit button stays visible
        getWindow().setAttributes(lp);
        buildUi();
    }

    @Override protected void onResume() {
        super.onResume();
        handler.post(tick);
        if (Prefs.mode(this) == Prefs.MODE_OFF) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override public void onBackPressed() {
        Toast.makeText(this, "Press and hold the exit button for 3 seconds to leave",
                Toast.LENGTH_SHORT).show();
    }

    private void updateClockBattery() {
        if (clockView != null) {
            clockView.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
        }
        if (batteryView != null) {
            int pct = -1;
            try {
                Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i != null) {
                    int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                    if (level >= 0 && scale > 0) pct = (int) (level * 100f / scale);
                }
            } catch (Exception ignored) {}
            batteryView.setText(pct >= 0 ? ("Battery " + pct + "%") : "Battery -");
        }
    }

    private TextView text(LinearLayout parent, String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(dp(16), dp(6), dp(16), dp(6));
        parent.addView(t);
        return t;
    }

    private Button pill(LinearLayout parent, String s, int fill, int fg) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(17);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setBackground(rounded(fill, fill == CARD ? STROKE : 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(28), dp(7), dp(28), dp(7));
        b.setLayoutParams(p);
        b.setPadding(dp(20), dp(18), dp(20), dp(18));
        parent.addView(b);
        return b;
    }

    private void buildUi() {
        final int mode = Prefs.mode(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(12), dp(44), dp(12), dp(44));
        scroll.addView(root);

        clockView = text(root, "--:--", 84, Color.rgb(220, 245, 228), false);
        batteryView = text(root, "Battery -", 22, ACCENT, true);
        text(root, Prefs.modeName(mode), 19, Color.rgb(240, 248, 242), true);
        text(root, modeHint(mode), 15, SUB, false);

        if (mode == Prefs.MODE_CALLS_IN_OUT || mode == Prefs.MODE_CUSTOM
                || mode == Prefs.MODE_SELECTED) {
            Button dial = pill(root, "Call (open dialer)", CARD, Color.WHITE);
            dial.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { startActivity(new Intent(Intent.ACTION_DIAL)); }
                    catch (Exception e) {
                        Toast.makeText(SaverActivity.this, "Could not open the dialer",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        if (Prefs.whitelistApplies(mode)) {
            Set<String> white = Prefs.allowedApps(this, mode);
            if (white.isEmpty()) {
                text(root, mode == Prefs.MODE_SELECTED
                        ? "No apps selected yet. Exit and choose 2-4 apps in the Apps tab."
                        : "No apps chosen yet. Exit and pick apps in the Apps tab.",
                        15, WARN, false);
            }
            // Allowed apps as pill buttons; Camera first and prominent (Tour).
            List<String> pkgs = new ArrayList<String>(white);
            Collections.sort(pkgs, new Comparator<String>() {
                @Override public int compare(String a, String b) {
                    if (Prefs.PKG_SAMSUNG_CAMERA.equals(a)) return -1;
                    if (Prefs.PKG_SAMSUNG_CAMERA.equals(b)) return 1;
                    return labelOf(a).compareToIgnoreCase(labelOf(b));
                }
            });
            for (final String pkg : pkgs) {
                boolean isCamera = Prefs.PKG_SAMSUNG_CAMERA.equals(pkg);
                Button b = pill(root,
                        "Open " + labelOf(pkg),
                        isCamera ? ACCENT : Color.rgb(18, 46, 30),
                        isCamera ? Color.BLACK : Color.WHITE);
                if (isCamera) {
                    b.setTextSize(20);
                    b.setTypeface(Typeface.DEFAULT_BOLD);
                    b.setPadding(dp(20), dp(24), dp(20), dp(24));
                }
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                        if (launch != null) startActivity(launch);
                        else Toast.makeText(SaverActivity.this, "Could not open that app",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }

        // Internet-off choice: guide to radios settings (normal APK cannot toggle them).
        if (mode == Prefs.MODE_CUSTOM && !Prefs.internetOn(this)) {
            text(root, "You chose to keep the internet off. Turn off Mobile data and Wi-Fi - "
                    + "calls will still come through. For the deepest saving, turn on Airplane "
                    + "mode, but then calls will not come through either.",
                    15, WARN, false);
            Button radios = pill(root, "Open internet settings", CARD, Color.WHITE);
            radios.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String[] actions = {Settings.ACTION_WIRELESS_SETTINGS,
                            Settings.ACTION_AIRPLANE_MODE_SETTINGS, Settings.ACTION_SETTINGS};
                    for (String a : actions) {
                        try { startActivity(new Intent(a)); return; } catch (Exception ignored) {}
                    }
                }
            });
        }

        // Emergency calling must always remain possible.
        Button emergency = pill(root, "Emergency call", CARD, Color.WHITE);
        emergency.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:999")));
                } catch (Exception e) {
                    try { startActivity(new Intent(Intent.ACTION_DIAL)); } catch (Exception ignored) {}
                }
            }
        });

        Button settings = pill(root, "Open Settings", CARD, Color.WHITE);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                catch (Exception ignored) {}
            }
        });

        final Button exit = pill(root, "Press & hold 3 seconds to exit",
                Color.rgb(52, 24, 24), Color.rgb(248, 180, 170));
        exit.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    exit.setText("Keep holding...");
                    exitRunnable = new Runnable() {
                        @Override public void run() { confirmExit(); }
                    };
                    handler.postDelayed(exitRunnable, 3000);
                    return true;
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    if (exitRunnable != null) handler.removeCallbacks(exitRunnable);
                    exit.setText("Press & hold 3 seconds to exit");
                    return true;
                }
                return false;
            }
        });

        setContentView(scroll);
        updateClockBattery();
    }

    private String labelOf(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private String modeHint(int mode) {
        switch (mode) {
            case Prefs.MODE_JUST_ON:
                return "Phone is just on. For deeper saving, keep Airplane mode and Samsung "
                        + "Maximum power saving on as well.";
            case Prefs.MODE_CALLS_IN:
                return "Only incoming calls will come through.";
            case Prefs.MODE_CALLS_IN_OUT:
                return "Only calls in and out will work.";
            case Prefs.MODE_INTERNET_WHITELIST:
                return "Internet is on; only your chosen apps will run.";
            case Prefs.MODE_SELECTED:
                return "Only your selected apps stay open; everything else is closed. "
                        + "Internet and basic calls stay on.";
            case Prefs.MODE_CUSTOM: {
                String preset = Prefs.presetName(this);
                return (preset.length() > 0 ? preset + " - " : "")
                        + "Only your chosen apps will run; everything else is off. "
                        + (Prefs.internetOn(this) ? "Internet stays on."
                                                  : "Internet kept off.");
            }
            default: return "";
        }
    }

    private void confirmExit() {
        new AlertDialog.Builder(this)
                .setTitle("Turn off saver mode?")
                .setMessage("Brightness, screen timeout and Do Not Disturb will be restored "
                        + "to how they were before.")
                .setPositiveButton("Yes, turn off", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        SaverService.stop(SaverActivity.this);
                        startActivity(new Intent(SaverActivity.this, MainActivity.class));
                        finish();
                    }
                })
                .setNegativeButton("No, keep it on", null)
                .show();
    }
}
