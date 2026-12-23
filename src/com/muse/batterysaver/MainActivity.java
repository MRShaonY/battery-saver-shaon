package com.muse.batterysaver;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Main screen (English): premium AMOLED-dark design with bottom navigation.
 * Tabs: Home (battery, status, Start/Stop, Selected Apps, Tour, General),
 * Modes (1-7),
 * Apps (picker + presets), Settings (permissions, internet choice,
 * Device Owner, GitHub updates, About). No single long scrolling page;
 * only the app list itself scrolls.
 */
public class MainActivity extends Activity {
    // Palette: true black for AMOLED, deep green accent.
    static final int BG = Color.BLACK;
    static final int CARD = Color.rgb(16, 22, 18);
    static final int CARD_SELECTED = Color.rgb(18, 46, 30);
    static final int STROKE = Color.rgb(38, 56, 44);
    static final int ACCENT = Color.rgb(52, 211, 130);
    static final int TEXT = Color.rgb(240, 248, 242);
    static final int SUB = Color.rgb(168, 190, 175);
    static final int WARN = Color.rgb(238, 205, 150);
    static final int DANGER = Color.rgb(248, 150, 140);
    static final int FIELD = Color.rgb(8, 12, 9);

    private static final int TAB_HOME = 0;
    private static final int TAB_MODES = 1;
    private static final int TAB_APPS = 2;
    private static final int TAB_SETTINGS = 3;

    private final View[] tabViews = new View[4];
    private final Button[] navButtons = new Button[4];
    private int currentTab = TAB_HOME;

    private TextView statusView;
    private TextView batteryView;
    private TextView homeModeView;
    private TextView homeAppsView;
    private Button startStopButton;
    private LinearLayout appListLayout;
    private TextView countView;
    private TextView permissionStatusView;
    private TextView checklistView;
    private TextView checklistTitleView;
    private Button setupButton;
    private LinearLayout checklistCard;
    // Guided setup wizard (v1.9): 7 steps, essential first.
    private static final int STEP_NOTIFICATIONS = 0;
    private static final int STEP_USAGE = 1;
    private static final int STEP_BATTERY = 2;
    private static final int STEP_DND = 3;
    private static final int STEP_WRITE = 4;
    private static final int STEP_INSTALL = 5;
    private static final int STEP_SHIZUKU = 6;
    private static final int SETUP_STEPS = 7;
    private boolean wizardActive = false;
    private int wizardStep = 0;
    private final boolean[] wizardSkipped = new boolean[SETUP_STEPS];
    // v1.11: Android "restricted settings" grey out Usage access (and can
    // affect DND / write settings) for sideloaded apps until the user taps
    // App info > overflow (top right) > Allow restricted settings.
    private final boolean[] wizardAttempted = new boolean[SETUP_STEPS];
    private boolean wizardReturnedUngranted = false;
    private AlertDialog wizardDialog;
    private boolean batteryWarnAcknowledged = false;
    private TextView shizukuStatusView;
    private TextView diagnosticsView;
    private Button installPendingButton;
    private LinearLayout updateBanner;
    private TextView updateBannerText;
    private EditText repoField;
    private Button internetOnButton;
    private Button internetOffButton;
    private boolean applyingPreset = false;
    // Apps tab edits one of two selections: Selected Apps Mode (max 4) or
    // the Custom / Mode 4 whitelist (unlimited, older choices preserved).
    private boolean editingSelectedApps = true;
    private final Set<String> selectedApps = new HashSet<String>();
    private Button targetSelectedButton;
    private Button targetCustomButton;
    private final List<LinearLayout> modeCards = new ArrayList<LinearLayout>();
    private final List<TextView> modeDots = new ArrayList<TextView>();

    private static final class AppEntry {
        String pkg; String label; Drawable icon; CheckBox check; LinearLayout row;
    }
    private final List<AppEntry> appEntries = new ArrayList<AppEntry>();
    private final Set<String> whitelist = new HashSet<String>();

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, STROKE, 20));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(p);
        parent.addView(c);
        return c;
    }

    private TextView text(LinearLayout parent, String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(3), 0, dp(3));
        parent.addView(t);
        return t;
    }

    private Button pill(LinearLayout parent, String s, int fill, int fg) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setBackground(rounded(fill, fill == CARD ? STROKE : 0, 999));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(5), 0, dp(5));
        b.setLayoutParams(p);
        parent.addView(b);
        return b;
    }

    private void section(LinearLayout parent, String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(19);
        t.setTextColor(ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4), dp(18), dp(4), dp(2));
        parent.addView(t);
    }

    private ScrollView scrollPage(LinearLayout[] outRoot) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(28));
        scroll.addView(root);
        outRoot[0] = root;
        return scroll;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        whitelist.addAll(Prefs.whitelist(this));
        selectedApps.addAll(Prefs.selectedApps(this));
        buildUi();
        checkStaleState();
        // Guided setup: Android cannot grant these special accesses at install
        // time, so ask properly on first launch / update and whenever an
        // essential permission is missing.
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                new Runnable() {
                    @Override public void run() { maybeAutoShowWizard(); }
                }, 500);
        // Silent update check (throttled to once per 6h, online only).
        Updater.setUpdateListener(new Updater.UpdateListener() {
            @Override public void onUpdateStateChanged() { refreshUpdateBanner(); }
        });
        Updater.maybeAutoCheck(this);
        ForceClose.setStatusListener(new ForceClose.StatusListener() {
            @Override public void onShizukuStatusChanged() {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        refreshChecklist();
                        refreshShizukuStatus();
                        refreshDiagnostics();
                        if (wizardActive && wizardStep == STEP_SHIZUKU) {
                            advanceWizardIfGranted();
                        }
                    }
                });
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
        updateBattery();
        refreshModeCards();
        refreshPermissionStatus();
        refreshInternetButtons();
        refreshPendingUpdateButton();
        refreshChecklist();
        refreshShizukuStatus();
        refreshDiagnostics();
        refreshUpdateBanner();
        // Returning from a system permission screen: re-check and move on.
        if (wizardActive) advanceWizardIfGranted();
    }

    @Override public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshChecklist();
        if (wizardActive) advanceWizardIfGranted();
    }

    /** If a mode was left active but the service died (crash/kill), restore
     *  original settings immediately so the user is never stuck. */
    private void checkStaleState() {
        if (Prefs.mode(this) != Prefs.MODE_OFF && !Prefs.isServiceRunning(this)) {
            SaverService.unsuspendAll(this);
            SettingsRestorer.restore(this);
            Prefs.setMode(this, Prefs.MODE_OFF);
            Toast.makeText(this,
                    "Previous saver mode was found stopped; all settings have been restored.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void updateBattery() {
        if (batteryView == null) return;
        int pct = -1;
        try {
            Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) {
                int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) pct = (int) (level * 100f / scale);
            }
        } catch (Exception ignored) {}
        batteryView.setText(pct >= 0 ? pct + "%" : "-%");
    }

    private void updateStatus() {
        int mode = Prefs.mode(this);
        boolean running = Prefs.isServiceRunning(this);
        if (statusView != null) {
            String extra = "";
            if (mode == Prefs.MODE_GENERAL) {
                extra = " - only the app you use runs; internet & calls on";
            } else if (mode == Prefs.MODE_SELECTED) {
                extra = " - " + selectedApps.size() + "/" + Prefs.MAX_SELECTED_APPS
                        + " apps stay open; internet & calls on";
            } else if (mode == Prefs.MODE_CUSTOM) {
                extra = (Prefs.presetName(this).length() > 0
                        ? " [" + Prefs.presetName(this) + "]" : "")
                        + (Prefs.internetOn(this) ? " - internet on" : " - internet kept off");
            }
            statusView.setText(mode == Prefs.MODE_OFF
                    ? "Saver mode is off"
                    : Prefs.modeName(mode) + extra + (running ? " - running" : " (service not running)"));
        }
        if (homeModeView != null) {
            homeModeView.setText("Selected: " + Prefs.modeName(Prefs.selectedMode(this)));
        }
        if (homeAppsView != null) {
            homeAppsView.setText("Selected Apps: " + selectedApps.size() + "/"
                    + Prefs.MAX_SELECTED_APPS + "  -  Custom allowed apps: " + whitelist.size()
                    + (Prefs.presetName(this).length() > 0
                            ? "  -  Preset: " + Prefs.presetName(this) : ""));
        }
        if (startStopButton != null) {
            boolean on = mode != Prefs.MODE_OFF;
            startStopButton.setText(on ? "Stop saver mode" : "Start saver mode");
            startStopButton.setBackground(rounded(on ? Color.rgb(52, 24, 24) : ACCENT,
                    on ? Color.rgb(120, 60, 55) : 0, 999));
            startStopButton.setTextColor(on ? DANGER : Color.BLACK);
        }
    }

    private String modeGlyph(int mode) {
        switch (mode) {
            case Prefs.MODE_JUST_ON: return "\u23FB";
            case Prefs.MODE_CALLS_IN: return "\u260E";
            case Prefs.MODE_CALLS_IN_OUT: return "\u21C4";
            case Prefs.MODE_INTERNET_WHITELIST: return "\u25CE";
            case Prefs.MODE_CUSTOM: return "\u2726";
            case Prefs.MODE_GENERAL: return "\u25D0";
            case Prefs.MODE_SELECTED: return "\u2713";
            default: return "\u25CF";
        }
    }

    private void refreshModeCards() {
        int selected = Prefs.selectedMode(this);
        for (int i = 0; i < modeCards.size(); i++) {
            int mode = i + 1;
            boolean sel = mode == selected;
            modeCards.get(i).setBackground(rounded(sel ? CARD_SELECTED : CARD,
                    sel ? ACCENT : STROKE, 20));
            modeDots.get(i).setText(sel ? "\u25CF" : "\u25CB");
            modeDots.get(i).setTextColor(sel ? ACCENT : SUB);
        }
        updateStatus();
    }

    // ------------------------------------------------------------------ UI
    private void buildUi() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        FrameLayout content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(content);

        tabViews[TAB_HOME] = buildHomeTab();
        tabViews[TAB_MODES] = buildModesTab();
        tabViews[TAB_APPS] = buildAppsTab();
        tabViews[TAB_SETTINGS] = buildSettingsTab();
        for (View v : tabViews) content.addView(v);

        // Bottom navigation bar
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Color.rgb(10, 15, 12));
        nav.setPadding(dp(10), dp(8), dp(10), dp(10));
        shell.addView(nav);
        String[] labels = {"\u2302\nHome", "\u25CE\nModes", "\u2630\nApps", "\u2699\nSettings"};
        for (int i = 0; i < 4; i++) {
            final int tab = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setTextSize(13);
            b.setAllCaps(false);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            p.setMargins(dp(4), 0, dp(4), 0);
            b.setLayoutParams(p);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTab(tab); }
            });
            navButtons[i] = b;
            nav.addView(b);
        }

        setContentView(shell);
        showTab(TAB_HOME);
        updateStatus();
        updateBattery();
    }

    private void showTab(int tab) {
        currentTab = tab;
        for (int i = 0; i < tabViews.length; i++) {
            tabViews[i].setVisibility(i == tab ? View.VISIBLE : View.GONE);
            boolean sel = i == tab;
            navButtons[i].setBackground(rounded(sel ? CARD_SELECTED : Color.TRANSPARENT,
                    sel ? ACCENT : 0, 16));
            navButtons[i].setTextColor(sel ? ACCENT : SUB);
            navButtons[i].setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tab == TAB_HOME) { updateBattery(); updateStatus(); }
        if (tab == TAB_SETTINGS) {
            refreshPermissionStatus();
            refreshInternetButtons();
            refreshPendingUpdateButton();
            refreshShizukuStatus();
            refreshDiagnostics();
        }
        if (tab == TAB_HOME) refreshChecklist();
    }

    /** Show/hide the Home update banner from the last check result. */
    private void refreshUpdateBanner() {
        if (updateBanner == null) return;
        String v = Updater.bannerVersion(this);
        if (v == null) {
            updateBanner.setVisibility(View.GONE);
        } else {
            updateBannerText.setText("Update available: v" + v);
            updateBanner.setVisibility(View.VISIBLE);
        }
    }

    private View buildHomeTab() {
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView page = scrollPage(holder);
        LinearLayout root = holder[0];

        // Update banner (v1.10): prominent, top of Home, when a newer
        // version is found; dismissible for that version.
        updateBanner = card(root);
        updateBanner.setBackground(rounded(CARD_SELECTED, ACCENT, 20));
        updateBannerText = text(updateBanner, "", 19, TEXT, true);
        text(updateBanner, "A new version is ready. Tap Update now to download "
                + "and install it - your settings and app choices are kept.",
                14, SUB, false);
        Button updateNow = pill(updateBanner, "Update now", ACCENT, Color.BLACK);
        updateNow.setTextSize(18);
        updateNow.setTypeface(Typeface.DEFAULT_BOLD);
        updateNow.setPadding(dp(16), dp(18), dp(16), dp(18));
        updateNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.downloadAvailable(MainActivity.this);
            }
        });
        Button dismissUpdate = pill(updateBanner, "Dismiss", CARD, TEXT);
        dismissUpdate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String v2 = Updater.bannerVersion(MainActivity.this);
                if (v2 != null) Prefs.setDismissedUpdateVersion(MainActivity.this, v2);
                refreshUpdateBanner();
            }
        });
        updateBanner.setVisibility(View.GONE);

        LinearLayout hero = card(root);
        text(hero, "Battery Saver Shaon", 29, TEXT, true);
        // Version + update button right at the top (v1.10), not buried in Settings.
        LinearLayout versionRow = new LinearLayout(this);
        versionRow.setOrientation(LinearLayout.HORIZONTAL);
        versionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams vrp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vrp.setMargins(0, dp(4), 0, dp(4));
        versionRow.setLayoutParams(vrp);
        hero.addView(versionRow);
        TextView versionChip = new TextView(this);
        versionChip.setText("Version " + Updater.currentVersion(this));
        versionChip.setTextSize(16);
        versionChip.setTextColor(ACCENT);
        versionChip.setTypeface(Typeface.DEFAULT_BOLD);
        versionChip.setBackground(rounded(CARD_SELECTED, ACCENT, 999));
        versionChip.setPadding(dp(14), dp(8), dp(14), dp(8));
        versionRow.addView(versionChip);
        Button checkUpdatesTop = new Button(this);
        checkUpdatesTop.setText("Check for updates");
        checkUpdatesTop.setTextSize(16);
        checkUpdatesTop.setAllCaps(false);
        checkUpdatesTop.setTextColor(Color.BLACK);
        checkUpdatesTop.setTypeface(Typeface.DEFAULT_BOLD);
        checkUpdatesTop.setBackground(rounded(ACCENT, 0, 999));
        checkUpdatesTop.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams cup = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cup.setMargins(dp(10), 0, 0, 0);
        checkUpdatesTop.setLayoutParams(cup);
        checkUpdatesTop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.checkManually(MainActivity.this);
            }
        });
        versionRow.addView(checkUpdatesTop);
        text(hero, "Extreme battery saver for Samsung Galaxy S24 Ultra and other Android phones",
                14, SUB, false);
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(heroRow);
        batteryView = new TextView(this);
        batteryView.setTextSize(54);
        batteryView.setTextColor(ACCENT);
        batteryView.setTypeface(Typeface.DEFAULT_BOLD);
        heroRow.addView(batteryView);
        LinearLayout heroSide = new LinearLayout(this);
        heroSide.setOrientation(LinearLayout.VERTICAL);
        heroSide.setPadding(dp(16), 0, 0, 0);
        heroRow.addView(heroSide);
        text(heroSide, "Battery now", 13, SUB, false);
        statusView = text(heroSide, "", 15, TEXT, true);
        homeModeView = text(hero, "", 15, SUB, false);
        homeAppsView = text(hero, "", 15, SUB, false);

        startStopButton = pill(root, "Start saver mode", ACCENT, Color.BLACK);
        startStopButton.setTextSize(18);
        startStopButton.setTypeface(Typeface.DEFAULT_BOLD);
        startStopButton.setPadding(dp(16), dp(18), dp(16), dp(18));
        startStopButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Prefs.mode(MainActivity.this) != Prefs.MODE_OFF) {
                    SaverService.stop(MainActivity.this);
                    Toast.makeText(MainActivity.this,
                            "Saver mode stopped; settings restored.", Toast.LENGTH_LONG).show();
                    updateStatus();
                } else {
                    startMode();
                }
            }
        });


        // Setup progress (v1.9 guided wizard): x/7 done, one big button.
        checklistCard = card(root);
        checklistTitleView = text(checklistCard, "Setup required", 19, TEXT, true);
        text(checklistCard, "Android does not allow these permissions to be granted "
                + "at install time or silently. Tap Start setup and allow each one "
                + "on the system screen that opens - the app guides you step by step "
                + "and ticks each one off.", 14, SUB, false);
        checklistView = text(checklistCard, "", 15, SUB, false);
        setupButton = pill(checklistCard, "Start setup", ACCENT, Color.BLACK);
        setupButton.setTextSize(18);
        setupButton.setTypeface(Typeface.DEFAULT_BOLD);
        setupButton.setPadding(dp(16), dp(18), dp(16), dp(18));
        setupButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSetupWizard(-1); }
        });

        // Selected Apps Mode quick-start (prominent): 2-4 chosen apps stay open
        LinearLayout selectedCard = card(root);
        selectedCard.setBackground(rounded(CARD_SELECTED, ACCENT, 20));
        text(selectedCard, "Your chosen apps only", 14, ACCENT, true);
        text(selectedCard, "Selected Apps Mode", 20, TEXT, true);
        text(selectedCard, "Choose 2-4 apps to keep open. Everything else stays closed. "
                + "Your selected apps run in the foreground and background with the internet "
                + "on, and basic calls always work. Pick the apps in the Apps tab "
                + "(maximum 4). Needs Usage access.", 15, SUB, false);
        Button selectedStart = pill(selectedCard, "Start Selected Apps Mode", ACCENT, Color.BLACK);
        selectedStart.setTextSize(17);
        selectedStart.setTypeface(Typeface.DEFAULT_BOLD);
        selectedStart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setSelectedMode(MainActivity.this, Prefs.MODE_SELECTED);
                refreshModeCards();
                if (selectedApps.isEmpty()) {
                    editingSelectedApps = true;
                    refreshSelectionTarget();
                    showTab(TAB_APPS);
                    Toast.makeText(MainActivity.this,
                            "Choose 2-4 apps to keep open, then start Selected Apps Mode.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                startMode();
            }
        });
        Button chooseApps = pill(selectedCard, "Choose apps (max 4)", CARD, TEXT);
        chooseApps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                editingSelectedApps = true;
                refreshSelectionTarget();
                showTab(TAB_APPS);
            }
        });

        // Tour quick-start (2 taps: this, then internet choice)
        LinearLayout tourCard = card(root);
        tourCard.setBackground(rounded(CARD_SELECTED, ACCENT, 20));
        text(tourCard, "Going on a tour?", 14, ACCENT, true);
        text(tourCard, "Tour mode - Camera only", 20, TEXT, true);
        text(tourCard, "Only the Camera runs; every other app is blocked and limited. "
                + "The camera needs no internet, so keeping the internet off saves the most. "
                + "Viewing photos from the camera still works; you can also tick Gallery in the Apps tab.",
                15, SUB, false);
        Button tour = pill(tourCard, "Start Tour mode - Camera only", ACCENT, Color.BLACK);
        tour.setTextSize(17);
        tour.setTypeface(Typeface.DEFAULT_BOLD);
        tour.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!isInstalled(Prefs.PKG_SAMSUNG_CAMERA)) {
                    Toast.makeText(MainActivity.this,
                            "Samsung Camera was not found on this phone; tick your camera app in the Apps tab.",
                            Toast.LENGTH_LONG).show();
                    applyPreset("Custom choice");
                    showTab(TAB_APPS);
                    return;
                }
                applyPreset("Tour - Camera only", Prefs.PKG_SAMSUNG_CAMERA);
                askInternetThenStart(Prefs.MODE_CUSTOM);
            }
        });

        // General Mode quick-start: normal use, one app at a time
        LinearLayout generalCard = card(root);
        text(generalCard, "Everyday use", 14, ACCENT, true);
        text(generalCard, "General Mode - One app at a time", 20, TEXT, true);
        text(generalCard, "Only the app you are using runs. When you leave an app, it is "
                + "closed. Internet and calls stay on, and there is no black saver screen - "
                + "use the phone normally. Warning: music, navigation and downloads in the "
                + "background will stop when you switch apps. Needs Usage access.",
                15, SUB, false);
        Button general = pill(generalCard, "Start General Mode", ACCENT, Color.BLACK);
        general.setTextSize(17);
        general.setTypeface(Typeface.DEFAULT_BOLD);
        general.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setSelectedMode(MainActivity.this, Prefs.MODE_GENERAL);
                refreshModeCards();
                startMode();
            }
        });

        LinearLayout note = card(root);
        text(note, "Honest note", 15, WARN, true);
        text(note, "A normal APK cannot fully stop Android system processes, or switch Airplane "
                + "mode / mobile data by itself. This app saves battery with a black screen, minimum "
                + "brightness, Do Not Disturb, blocking non-allowed apps and limiting background "
                + "processes - and never shows fake saving percentages. Settings, uninstall, launcher, "
                + "keyboard, dialer and emergency calls are never blocked. Android does not let "
                + "a normal app force-close other apps: for REAL force-close, set up Shizuku "
                + "(free, no root, no PC) in Settings > Force-close engine. Without Shizuku, "
                + "apps are only blocked from opening and weakly limited in the background. "
                + "System apps are not closed, for stability.", 14, SUB, false);
        return page;
    }

    private View buildModesTab() {
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView page = scrollPage(holder);
        LinearLayout root = holder[0];
        text(root, "Choose a mode", 24, TEXT, true);
        text(root, "Tap a mode to select it, then start it here or from Home. "
                + "Selected Apps Mode keeps your chosen 2-4 apps open and closes "
                + "everything else. Custom and Mode 4 use your allowed apps from the "
                + "Apps tab. General Mode needs no app selection - whichever app you "
                + "open is the one that runs.", 14, SUB, false);
        for (int m = 1; m <= 7; m++) {
            final int mode = m;
            LinearLayout c = card(root);
            c.setClickable(true);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            c.addView(row);
            TextView glyph = new TextView(this);
            glyph.setText(modeGlyph(mode));
            glyph.setTextSize(26);
            glyph.setTextColor(ACCENT);
            glyph.setPadding(0, 0, dp(14), 0);
            row.addView(glyph);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(col);
            text(col, Prefs.modeName(mode), 17, TEXT, true);
            text(col, Prefs.modeDescription(mode), 14, SUB, false);
            TextView dot = new TextView(this);
            dot.setTextSize(22);
            dot.setPadding(dp(10), 0, 0, 0);
            row.addView(dot);
            modeCards.add(c);
            modeDots.add(dot);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.setSelectedMode(MainActivity.this, mode);
                    refreshModeCards();
                }
            });
        }
        Button start = pill(root, "Start selected mode", ACCENT, Color.BLACK);
        start.setTextSize(17);
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setPadding(dp(16), dp(16), dp(16), dp(16));
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startMode(); }
        });
        return page;
    }

    private View buildAppsTab() {
        // Header (presets/search/count) stays fixed; only the app list scrolls.
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(22), dp(18), dp(12));

        text(root, "Allowed apps", 24, TEXT, true);
        text(root, "Selected Apps Mode: choose 2-4 apps to keep open (maximum 4); "
                + "everything else stays closed. Custom / Mode 4 keep their own separate "
                + "allowed-apps list, so an older Custom selection of more than 4 apps is "
                + "not changed. Calls, Settings, uninstall, keyboard and emergency calls "
                + "are always allowed; no tick needed.", 14, SUB, false);
        LinearLayout targetRow = new LinearLayout(this);
        targetRow.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(targetRow);
        targetSelectedButton = pill(targetRow, "Selected Apps (max 4)", CARD, TEXT);
        LinearLayout.LayoutParams tp1 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tp1.setMargins(dp(4), dp(5), dp(4), dp(5));
        targetSelectedButton.setLayoutParams(tp1);
        targetSelectedButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                editingSelectedApps = true;
                refreshSelectionTarget();
            }
        });
        targetCustomButton = pill(targetRow, "Custom / Mode 4", CARD, TEXT);
        LinearLayout.LayoutParams tp2 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tp2.setMargins(dp(4), dp(5), dp(4), dp(5));
        targetCustomButton.setLayoutParams(tp2);
        targetCustomButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                editingSelectedApps = false;
                refreshSelectionTarget();
            }
        });

        LinearLayout presetRow1 = new LinearLayout(this);
        presetRow1.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(presetRow1);
        LinearLayout presetRow2 = new LinearLayout(this);
        presetRow2.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(presetRow2);
        addPresetPill(presetRow1, "Tour - Camera only", "Tour - Camera only",
                new String[]{Prefs.PKG_SAMSUNG_CAMERA});
        addPresetPill(presetRow1, "WhatsApp only", "WhatsApp only",
                new String[]{Prefs.PKG_WHATSAPP});
        addPresetPill(presetRow2, "Calls + Camera", "Calls + Camera",
                new String[]{Prefs.PKG_SAMSUNG_CAMERA});
        Button custom = pill(presetRow2, "Custom choice", CARD, TEXT);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cp.setMargins(dp(4), dp(5), dp(4), dp(5));
        custom.setLayoutParams(cp);
        custom.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                applyPreset("Custom choice");
                Toast.makeText(MainActivity.this,
                        "Tick the apps you want below, then start the saver.",
                        Toast.LENGTH_LONG).show();
            }
        });

        EditText search = new EditText(this);
        search.setHint("Search apps (e.g. Camera, WhatsApp)...");
        search.setTextColor(TEXT);
        search.setHintTextColor(SUB);
        search.setTextSize(16);
        search.setSingleLine(true);
        search.setBackground(rounded(FIELD, STROKE, 999));
        search.setPadding(dp(18), dp(14), dp(18), dp(14));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, dp(10), 0, dp(4));
        search.setLayoutParams(sp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence cs, int a, int b, int cc) {}
            @Override public void onTextChanged(CharSequence cs, int a, int b, int cc) {
                filterAppList(cs == null ? "" : cs.toString());
            }
            @Override public void afterTextChanged(Editable e) {}
        });
        root.addView(search);
        countView = text(root, "", 16, ACCENT, true);
        updateCount();

        ScrollView listScroll = new ScrollView(this);
        listScroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        appListLayout = new LinearLayout(this);
        appListLayout.setOrientation(LinearLayout.VERTICAL);
        appListLayout.setBackground(rounded(CARD, STROKE, 20));
        appListLayout.setPadding(dp(10), dp(8), dp(10), dp(8));
        text(appListLayout, "Loading apps...", 15, SUB, false);
        listScroll.addView(appListLayout);
        root.addView(listScroll);
        loadAppList();
        return root;
    }

    private void addPresetPill(LinearLayout row, String label, final String presetName,
                               final String[] pkgs) {
        Button b = pill(row, label, CARD, TEXT);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(4), dp(5), dp(4), dp(5));
        b.setLayoutParams(p);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                applyPreset(presetName, pkgs);
                Toast.makeText(MainActivity.this,
                        presetName + " selected. Adjust the ticks if you like, then start the saver.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private View buildSettingsTab() {
        LinearLayout[] holder = new LinearLayout[1];
        ScrollView page = scrollPage(holder);
        LinearLayout root = holder[0];
        text(root, "Settings", 24, TEXT, true);


        // ---- Force-close engine (Shizuku) ----
        section(root, "Force-close engine");
        LinearLayout engine = card(root);
        text(engine, "Why apps were not really closing: Android does not allow a "
                + "normal app to force-close other apps. The old background limit is "
                + "almost a no-op on modern Android. Real force-close (am force-stop) "
                + "needs shell privileges, which Shizuku provides without root and "
                + "without a PC. Set it up once; after a phone reboot, start Shizuku "
                + "again.", 14, SUB, false);
        shizukuStatusView = text(engine, "", 15, TEXT, true);
        Button installShizuku = pill(engine, "Install Shizuku", ACCENT, Color.BLACK);
        installShizuku.setTypeface(Typeface.DEFAULT_BOLD);
        installShizuku.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (ForceClose.isShizukuInstalled(MainActivity.this)) {
                    try {
                        Intent i = getPackageManager()
                                .getLaunchIntentForPackage(ForceClose.SHIZUKU_PKG);
                        if (i != null) { startActivity(i); return; }
                    } catch (Exception ignored) {}
                }
                openUrl("market://details?id=" + ForceClose.SHIZUKU_PKG,
                        "https://play.google.com/store/apps/details?id="
                                + ForceClose.SHIZUKU_PKG);
            }
        });
        Button grantShizuku = pill(engine, "Grant Shizuku permission", CARD, TEXT);
        grantShizuku.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!ForceClose.requestPermission(MainActivity.this)) {
                    Toast.makeText(MainActivity.this,
                            "Shizuku is not running yet. Open Shizuku and start it "
                                    + "via Wireless debugging first (see Setup guide).",
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        Button guide = pill(engine, "Setup guide (Samsung, no PC, no root)", CARD, TEXT);
        guide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showShizukuGuide(); }
        });

        // ---- Diagnostics ----
        section(root, "Diagnostics");
        LinearLayout diag = card(root);
        text(diag, "Use this to verify the saver is really working while a mode is on.",
                14, SUB, false);
        diagnosticsView = text(diag, "", 14, SUB, false);
        Button refreshDiag = pill(diag, "Refresh diagnostics", CARD, TEXT);
        refreshDiag.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                refreshDiagnostics();
                refreshShizukuStatus();
                refreshChecklist();
            }
        });

        // ---- Permissions ----
        section(root, "Permissions");
        LinearLayout perm = card(root);
        text(perm, "Android does not allow these special accesses to be granted at "
                + "install time or silently - you tap Allow on each system screen. "
                + "Use the guided setup below and the app walks you through all 7 "
                + "steps in order, ticking each one off. Essential: Notifications, "
                + "Usage access and Ignore battery optimisation. Without Usage access "
                + "the guard cannot work at all: the saver cannot detect which app is "
                + "in front, so it cannot bring you back or close background apps.",
                14, SUB, false);
        Button wizard = pill(perm, "Open guided setup (7 steps)", ACCENT, Color.BLACK);
        wizard.setTypeface(Typeface.DEFAULT_BOLD);
        wizard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSetupWizard(-1); }
        });
        text(perm, "If a toggle is greyed out and says \"Controlled by restricted "
                + "setting\" (or \"App was denied access\"), Android is blocking "
                + "this sideloaded app. Fix it once: tap Open App info below, "
                + "then the overflow menu (three dots, top right) > Allow "
                + "restricted settings > Allow. Then come back and turn on "
                + "Usage access (same fix if Do Not Disturb / Modify system "
                + "settings are greyed out).", 14, WARN, false);
        Button appInfo = pill(perm,
                "Open App info (Allow restricted settings)", CARD, TEXT);
        appInfo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openAppInfoSettings(); }
        });
        Button notif = pill(perm, "Notifications (Stop button while a mode is on)", CARD, TEXT);
        notif.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchStepAction(STEP_NOTIFICATIONS); }
        });
        Button dnd = pill(perm, "Do Not Disturb access (silence except calls)", CARD, TEXT);
        dnd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openSettings(new String[]{Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                        Settings.ACTION_SETTINGS});
            }
        });
        Button write = pill(perm, "Modify system settings (brightness / timeout)", CARD, TEXT);
        write.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openSettingsUri(Settings.ACTION_MANAGE_WRITE_SETTINGS);
            }
        });
        Button usage = pill(perm, "Usage access (guard + Selected / General Mode)", CARD, TEXT);
        usage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(MainActivity.this,
                        "Choose Battery Saver Shaon and turn on Usage access. "
                                + "If the toggle is greyed (restricted setting), use "
                                + "Open App info > three dots > Allow restricted "
                                + "settings first. Settings/uninstall never blocked.",
                        Toast.LENGTH_LONG).show();
                openUsageAccessSettings();
            }
        });
        Button battery = pill(perm, "Ignore battery optimisation (keep service alive)", CARD, TEXT);
        battery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                        Toast.makeText(MainActivity.this, "Already allowed.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } catch (Exception ignored) {}
                openSettingsUri(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            }
        });
        Button installUnknown = pill(perm,
                "Install unknown apps (for in-app updates)", CARD, TEXT);
        installUnknown.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchStepAction(STEP_INSTALL); }
        });
        Button dev = pill(perm, "Developer options (background process limit)", CARD, TEXT);
        dev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(MainActivity.this,
                        "In Developer options set Background process limit to \"At most 1 process\". "
                                + "Set it back to Standard limit for normal use.",
                        Toast.LENGTH_LONG).show();
                openSettings(new String[]{Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                        Settings.ACTION_SETTINGS});
            }
        });
        permissionStatusView = text(perm, "", 14, SUB, false);

        // ---- Internet choice ----
        section(root, "Internet in Custom mode");
        LinearLayout net = card(root);
        text(net, "Separate from which apps may run. Keeping the internet off saves much more "
                + "(recommended for Tour / Camera only). A normal APK cannot switch mobile data, "
                + "Wi-Fi or Airplane mode itself, so the saver screen guides you to the settings.",
                14, SUB, false);
        LinearLayout netRow = new LinearLayout(this);
        netRow.setOrientation(LinearLayout.HORIZONTAL);
        net.addView(netRow);
        internetOnButton = pill(netRow, "Keep internet on", CARD, TEXT);
        internetOffButton = pill(netRow, "Keep internet off", CARD, TEXT);
        LinearLayout.LayoutParams np1 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        np1.setMargins(dp(4), dp(5), dp(4), dp(5));
        internetOnButton.setLayoutParams(np1);
        LinearLayout.LayoutParams np2 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        np2.setMargins(dp(4), dp(5), dp(4), dp(5));
        internetOffButton.setLayoutParams(np2);
        internetOnButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setInternetOn(MainActivity.this, true);
                refreshInternetButtons();
            }
        });
        internetOffButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setInternetOn(MainActivity.this, false);
                refreshInternetButtons();
            }
        });

        // ---- Samsung tips ----
        section(root, "Samsung Galaxy S24 Ultra tips");
        LinearLayout sam = card(root);
        text(sam, "Your phone has strong built-in Power saving: Settings > Battery > Power saving. "
                + "Options include Turn off Always On Display, Limit CPU speed to 70%, Decrease "
                + "brightness and Turn off 5G. For the deepest saving use Limit apps and Home screen "
                + "(Maximum power saving) together with Mode 1 or Tour mode. Also put unneeded apps "
                + "in Settings > Battery > Background usage limits > Sleeping apps. Labels may vary "
                + "slightly by One UI version.", 14, SUB, false);
        Button samsungBattery = pill(sam, "Open Battery settings", CARD, TEXT);
        samsungBattery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openSettings(new String[]{"android.settings.BATTERY_SAVER_SETTINGS",
                        Settings.ACTION_BATTERY_SAVER_SETTINGS, Settings.ACTION_SETTINGS});
            }
        });
        Button airplane = pill(sam, "Open Airplane mode settings", CARD, TEXT);
        airplane.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openSettings(new String[]{Settings.ACTION_AIRPLANE_MODE_SETTINGS,
                        Settings.ACTION_SETTINGS});
            }
        });

        // ---- Updates (GitHub Releases) ----
        section(root, "Updates");
        LinearLayout upd = card(root);
        text(upd, "Battery Saver Shaon", 17, TEXT, true);
        text(upd, "Version " + Updater.currentVersion(this) + "  -  Publisher: Muse", 15, SUB, false);
        text(upd, "Updates come from GitHub Releases (MRShaonY/battery-saver-shaon by default). "
                + "You can change the public GitHub repository "
                + "as owner/repo, save it, and the app will check for a newer release "
                + "(automatically on open, at most once every 6 hours, and whenever you tap "
                + "Check for updates). When a new version is found, tap Download & install in "
                + "the dialog. The repository must be public; each release must attach "
                + "BatterySaverShaon.apk with a tag like v1.9, signed with the same key.",
                14, SUB, false);
        repoField = new EditText(this);
        repoField.setHint("owner/repo (e.g. MRShaonY/battery-saver-shaon)");
        repoField.setText(Prefs.githubRepo(this));
        repoField.setTextColor(TEXT);
        repoField.setHintTextColor(SUB);
        repoField.setTextSize(16);
        repoField.setSingleLine(true);
        repoField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        repoField.setBackground(rounded(FIELD, STROKE, 14));
        repoField.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, dp(8), 0, dp(4));
        repoField.setLayoutParams(rp);
        upd.addView(repoField);
        Button saveRepo = pill(upd, "Save repository", CARD, TEXT);
        saveRepo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String raw = repoField.getText() == null ? "" : repoField.getText().toString();
                if (raw.trim().length() == 0) {
                    Prefs.setGithubRepo(MainActivity.this, "");
                    Toast.makeText(MainActivity.this,
                            "Repository cleared. Set your GitHub repository (owner/repo) to enable updates.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                String slug = Updater.normaliseSlug(raw);
                if (slug == null) {
                    Toast.makeText(MainActivity.this,
                            "That does not look like owner/repo. Example: MRShaonY/battery-saver-shaon",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                Prefs.setGithubRepo(MainActivity.this, slug);
                repoField.setText(slug);
                Toast.makeText(MainActivity.this, "Saved: " + slug, Toast.LENGTH_SHORT).show();
            }
        });
        Button check = pill(upd, "Check for updates", ACCENT, Color.BLACK);
        check.setTypeface(Typeface.DEFAULT_BOLD);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Save whatever is in the field first, so Check just works.
                String raw = repoField.getText() == null ? "" : repoField.getText().toString();
                String slug = Updater.normaliseSlug(raw);
                if (slug != null) {
                    Prefs.setGithubRepo(MainActivity.this, slug);
                    repoField.setText(slug);
                }
                Updater.checkManually(MainActivity.this);
            }
        });
        installPendingButton = pill(upd, "Install downloaded update", CARD_SELECTED, ACCENT);
        installPendingButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                File f = Updater.pendingUpdateFile(MainActivity.this);
                if (f != null) Updater.installDownloaded(MainActivity.this, f);
                else Toast.makeText(MainActivity.this,
                        "No downloaded update found. Tap Check for updates first.",
                        Toast.LENGTH_LONG).show();
                refreshPendingUpdateButton();
            }
        });

        // ---- Device Owner (advanced, off by default) ----
        section(root, "Advanced (optional): Device Owner");
        LinearLayout adv = card(root);
        text(adv, "Off by default. Only if this app is set up as Device Owner and you turn "
                + "this on can other apps truly be suspended. Warning: Device Owner setup "
                + "usually requires no accounts on the phone, a computer with ADB, and can be "
                + "hard to remove. To avoid any risk of being unable to uninstall, do not enable "
                + "this for normal use.", 14, WARN, false);
        final CheckBox doCheck = new CheckBox(this);
        doCheck.setText("Use Device Owner suspension (only if Device Owner)");
        doCheck.setTextColor(TEXT);
        doCheck.setTextSize(16);
        doCheck.setChecked(Prefs.deviceOwnerSuspensionEnabled(this));
        doCheck.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Warning")
                            .setMessage("This only works if the app is set up as Device Owner. "
                                    + "Other apps will be suspended. Everything is unsuspended "
                                    + "when you stop, but please enable it only if you understand the risk.")
                            .setPositiveButton("I understand, enable", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    Prefs.setDeviceOwnerSuspensionEnabled(MainActivity.this, true);
                                }
                            })
                            .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    doCheck.setChecked(false);
                                }
                            })
                            .show();
                } else {
                    Prefs.setDeviceOwnerSuspensionEnabled(MainActivity.this, false);
                    SaverService.unsuspendAll(MainActivity.this);
                }
            }
        });
        adv.addView(doCheck);
        Button clearOwner = pill(adv, "Unsuspend all & remove Device Owner", CARD, TEXT);
        clearOwner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearDeviceOwner(); }
        });
        text(adv, "ADB commands (experienced users only):\n"
                + "adb shell dpm set-device-owner com.muse.batterysaver/.AdminReceiver\n"
                + "Optional Airplane-mode toggle permission:\n"
                + "adb shell pm grant com.muse.batterysaver android.permission.WRITE_SECURE_SETTINGS",
                13, SUB, false);

        // ---- About / uninstall ----
        section(root, "About & uninstall");
        LinearLayout about = card(root);
        text(about, "Battery Saver Shaon " + Updater.currentVersion(this)
                + "\nPublisher: Muse\nPackage: com.muse.batterysaver", 15, TEXT, false);
        text(about, "To uninstall: Settings > Apps > Battery Saver Shaon > Uninstall. "
                + "This app never blocks Settings or the uninstaller. If you granted Usage access "
                + "or Do Not Disturb access, you can revoke them first in Settings > Apps > "
                + "Special access. If anything ever goes wrong, restart the phone in Safe Mode "
                + "(press and hold Power, then long-press Power off) and uninstall there. "
                + "If Device Owner was enabled, tap \"Unsuspend all & remove Device Owner\" above first.",
                14, SUB, false);
        return page;
    }


    // ------------------------------------------------- Checklist / Shizuku
    private boolean notificationsGranted() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean batteryExempt() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) { return false; }
    }

    private void refreshChecklist() {
        if (checklistView == null) return;
        int done = setupDoneCount();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SETUP_STEPS; i++) {
            boolean ok = stepGranted(i);
            sb.append(ok ? "\u2713" : "\u2717").append(" ")
              .append(stepName(i));
            if (stepEssential(i)) sb.append(" (essential)");
            if (!ok && i == STEP_USAGE) sb.append(" - NOT granted: guard cannot work!");
            if (i == STEP_SHIZUKU) {
                int shizuku = ForceClose.status(this);
                sb.append(": ").append(shizuku == ForceClose.STATUS_READY
                        ? "Ready - real force-close ON"
                        : shizuku == ForceClose.STATUS_NO_PERMISSION
                              ? "running, permission needed"
                        : shizuku == ForceClose.STATUS_NOT_RUNNING
                              ? "installed, not running"
                              : "not installed - apps cannot be force-closed");
            }
            if (i < SETUP_STEPS - 1) sb.append("\n");
        }
        checklistView.setText(sb.toString());
        boolean essentialOk = !essentialMissing();
        boolean allOk = done == SETUP_STEPS;
        if (checklistTitleView != null) {
            checklistTitleView.setText(allOk ? "Setup complete (" + done + "/"
                    + SETUP_STEPS + ")"
                    : essentialOk ? "Setup progress (" + done + "/" + SETUP_STEPS + " done)"
                    : "Setup required (" + done + "/" + SETUP_STEPS + " done)");
            checklistTitleView.setTextColor(allOk ? ACCENT : WARN);
        }
        if (setupButton != null) {
            setupButton.setText(allOk ? "Review setup"
                    : done == 0 ? "Start setup" : "Continue setup");
            setupButton.setVisibility(allOk ? View.GONE : View.VISIBLE);
        }
        if (checklistCard != null) {
            checklistCard.setBackground(rounded(allOk ? CARD : CARD_SELECTED,
                    allOk ? STROKE : WARN, 20));
        }
    }

    private void refreshShizukuStatus() {
        if (shizukuStatusView == null) return;
        shizukuStatusView.setText("Status: " + ForceClose.statusText(this));
        shizukuStatusView.setTextColor(
                ForceClose.isReady(this) ? ACCENT : WARN);
    }

    private String appLabel(String pkg) {
        if (pkg == null || pkg.length() == 0) return "(none yet)";
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0)).toString()
                    + " (" + pkg + ")";
        } catch (Exception e) { return pkg; }
    }

    private String timeText(long at) {
        if (at <= 0) return "never";
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date(at));
    }

    private void refreshDiagnostics() {
        if (diagnosticsView == null) return;
        StringBuilder sb = new StringBuilder();
        String fg = Prefs.hasUsageAccess(this) ? Prefs.foregroundPackage(this) : null;
        if (fg == null || fg.length() == 0) fg = Prefs.lastForeground(this);
        sb.append("- Last detected foreground app: ").append(appLabel(fg))
          .append(" at ").append(timeText(Prefs.lastForegroundAt(this))).append("\n");
        int count = Prefs.lastForceClosedCount(this);
        sb.append("- Last force-closed: ");
        if (count == 0) {
            sb.append("nothing yet - start a mode and switch apps");
        } else {
            sb.append(count).append(" app(s) at ")
              .append(timeText(Prefs.lastForceClosedAt(this)))
              .append(Prefs.lastForceClosedViaShizuku(this)
                      ? " via Shizuku (real force-stop)"
                      : " via weak fallback (Shizuku not ready)")
              .append("\n  ").append(Prefs.lastForceClosed(this));
        }
        sb.append("\n- Usage access: ")
          .append(Prefs.hasUsageAccess(this) ? "granted" : "NOT granted - guard cannot work");
        sb.append("\n- Battery optimisation exemption: ")
          .append(batteryExempt() ? "granted (unrestricted)" : "not granted");
        sb.append("\n- Notifications: ")
          .append(notificationsGranted() ? "granted" : "not granted");
        sb.append("\n- Force-close engine: ").append(ForceClose.statusText(this));
        diagnosticsView.setText(sb.toString());
    }

    private void openUrl(String primary, String fallback) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(primary)));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fallback)));
            } catch (Exception ignored) {
                Toast.makeText(this, "Could not open the link.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showShizukuGuide() {
        new AlertDialog.Builder(this)
                .setTitle("Shizuku setup (Samsung, no PC, no root)")
                .setMessage("Shizuku gives this app shell privileges so it can really "
                        + "force-close other apps (am force-stop). One-time setup:\n\n"
                        + "1. Install Shizuku (button above, free on Play Store).\n"
                        + "2. Enable Developer options: Settings > About phone > "
                        + "Software information > tap Build number 7 times.\n"
                        + "3. Settings > Developer options > turn ON Wireless debugging "
                        + "(stay on Wi-Fi).\n"
                        + "4. Open Shizuku > Start via Wireless debugging > Pairing. "
                        + "Tap Pair device with pairing code in Wireless debugging "
                        + "settings and enter the 6-digit code in the Shizuku "
                        + "notification.\n"
                        + "5. In Shizuku tap Start. Then come back here and tap "
                        + "Grant Shizuku permission and allow Battery Saver Shaon.\n"
                        + "6. Status above should say Ready. Start General / Selected "
                        + "Apps Mode and switch apps - the previous app is now really "
                        + "force-closed (check Diagnostics).\n\n"
                        + "Notes: Shizuku stops when the phone restarts - open Shizuku "
                        + "and tap Start again after a reboot (pairing is remembered). "
                        + "Settings, uninstall, launcher, keyboard, dialer, emergency "
                        + "calls and Shizuku itself are never force-closed.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void refreshPermissionStatus() {
        if (permissionStatusView == null) return;
        StringBuilder sb = new StringBuilder("Current permission status:\n");
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            sb.append("- Do Not Disturb access: ")
              .append(nm != null && nm.isNotificationPolicyAccessGranted() ? "granted" : "not granted")
              .append("\n");
        } catch (Exception ignored) {}
        sb.append("- Modify system settings: ")
          .append(Settings.System.canWrite(this) ? "granted" : "not granted").append("\n");
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            sb.append("- Ignore battery optimisation: ")
              .append(pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())
                      ? "granted" : "not granted").append("\n");
        } catch (Exception ignored) {}
        sb.append("- Usage access (guard): ")
          .append(Prefs.hasUsageAccess(this) ? "granted" : "not granted - guard will not work")
          .append("\n");
        sb.append("- Notifications: ")
          .append(notificationsGranted() ? "granted" : "not granted").append("\n");
        sb.append("- Install unknown apps (updates): ")
          .append(stepGranted(STEP_INSTALL) ? "granted" : "not granted").append("\n");
        sb.append("- Force-close engine (Shizuku): ")
          .append(ForceClose.statusText(this));
        permissionStatusView.setText(sb.toString());
    }

    private void refreshInternetButtons() {
        if (internetOnButton == null || internetOffButton == null) return;
        boolean on = Prefs.internetOn(this);
        internetOnButton.setBackground(rounded(on ? CARD_SELECTED : CARD, on ? ACCENT : STROKE, 999));
        internetOnButton.setTextColor(on ? ACCENT : TEXT);
        internetOffButton.setBackground(rounded(!on ? CARD_SELECTED : CARD, !on ? ACCENT : STROKE, 999));
        internetOffButton.setTextColor(!on ? ACCENT : TEXT);
    }

    private void refreshPendingUpdateButton() {
        if (installPendingButton == null) return;
        installPendingButton.setVisibility(
                Updater.pendingUpdateFile(this) != null ? View.VISIBLE : View.GONE);
    }


    // ------------------------------------------------- Guided setup wizard
    private String stepName(int step) {
        switch (step) {
            case STEP_NOTIFICATIONS: return "Notifications";
            case STEP_USAGE: return "Usage access";
            case STEP_BATTERY: return "Ignore battery optimisation";
            case STEP_DND: return "Do Not Disturb access";
            case STEP_WRITE: return "Modify system settings";
            case STEP_INSTALL: return "Install unknown apps";
            default: return "Shizuku force-close";
        }
    }

    private String stepWhy(int step) {
        switch (step) {
            case STEP_NOTIFICATIONS:
                return "Shows the running-mode notification with the Stop button.";
            case STEP_USAGE:
                return "Lets the saver see which app is in front, so it can block "
                        + "and close non-allowed apps. Without this the guard "
                        + "cannot work at all.";
            case STEP_BATTERY:
                return "Stops Samsung from killing the saver service in the "
                        + "background while a mode is on.";
            case STEP_DND:
                return "Silences calls and alerts in the quiet modes "
                        + "(except the calls a mode allows).";
            case STEP_WRITE:
                return "Lowers brightness and screen timeout on the saver "
                        + "screen, and restores them when you exit.";
            case STEP_INSTALL:
                return "Lets the in-app updater install new versions from GitHub.";
            default:
                return "Real force-close of other apps. Android does not let a "
                        + "normal app force-stop others; Shizuku (free, no root, "
                        + "no PC) provides that power.";
        }
    }

    private boolean stepEssential(int step) {
        return step == STEP_NOTIFICATIONS || step == STEP_USAGE
                || step == STEP_BATTERY;
    }

    private boolean stepGranted(int step) {
        try {
            switch (step) {
                case STEP_NOTIFICATIONS: return notificationsGranted();
                case STEP_USAGE: return Prefs.hasUsageAccess(this);
                case STEP_BATTERY: return batteryExempt();
                case STEP_DND: {
                    NotificationManager nm = (NotificationManager)
                            getSystemService(NOTIFICATION_SERVICE);
                    return nm != null && nm.isNotificationPolicyAccessGranted();
                }
                case STEP_WRITE: return Settings.System.canWrite(this);
                case STEP_INSTALL:
                    return Build.VERSION.SDK_INT < 26
                            || getPackageManager().canRequestPackageInstalls();
                default: return ForceClose.isReady(this);
            }
        } catch (Exception e) { return false; }
    }

    private int setupDoneCount() {
        int n = 0;
        for (int i = 0; i < SETUP_STEPS; i++) if (stepGranted(i)) n++;
        return n;
    }

    private boolean essentialMissing() {
        return !stepGranted(STEP_NOTIFICATIONS) || !stepGranted(STEP_USAGE)
                || !stepGranted(STEP_BATTERY);
    }

    /** First missing, non-skipped step scanning from {@code from}, wrapping. */
    private int nextMissingStep(int from) {
        for (int k = 0; k < SETUP_STEPS; k++) {
            int i = (from + k) % SETUP_STEPS;
            if (!stepGranted(i) && !wizardSkipped[i]) return i;
        }
        return -1;
    }

    private void maybeAutoShowWizard() {
        if (isFinishing() || wizardActive) return;
        int seenVersion = Prefs.sp(this).getInt("setup_wizard_version", 0);
        boolean anyMissing = setupDoneCount() < SETUP_STEPS;
        if (essentialMissing() || (anyMissing && seenVersion < 11)) {
            Prefs.sp(this).edit().putInt("setup_wizard_version", 11).apply();
            openSetupWizard(-1);
        }
    }

    /** Open the wizard at {@code startStep}, or the first missing step if -1. */
    private void openSetupWizard(int startStep) {
        for (int i = 0; i < SETUP_STEPS; i++) {
            wizardSkipped[i] = false;
            wizardAttempted[i] = false;
        }
        wizardReturnedUngranted = false;
        int step = startStep >= 0 && !stepGranted(startStep)
                ? startStep : nextMissingStep(0);
        if (step < 0) {
            Toast.makeText(this, "Setup complete - all " + SETUP_STEPS
                    + " permissions granted.", Toast.LENGTH_LONG).show();
            refreshChecklist();
            return;
        }
        wizardActive = true;
        wizardStep = step;
        showWizardStep();
    }

    private void closeWizard() {
        wizardActive = false;
        if (wizardDialog != null) {
            try { wizardDialog.dismiss(); } catch (Exception ignored) {}
            wizardDialog = null;
        }
        refreshChecklist();
        refreshPermissionStatus();
    }

    /** Called on return from a system screen: tick off and auto-advance. */
    private void advanceWizardIfGranted() {
        if (!wizardActive) return;
        refreshChecklist();
        if (!stepGranted(wizardStep)) {
            // Returned from a system screen still ungranted: say so plainly
            // and show the restricted-settings fix instead of looping.
            if (wizardAttempted[wizardStep]) wizardReturnedUngranted = true;
            showWizardStep();
            return;
        }
        wizardReturnedUngranted = false;
        int next = nextMissingStep(wizardStep + 1);
        if (next < 0) {
            int done = setupDoneCount();
            boolean essentialOk = !essentialMissing();
            closeWizard();
            new AlertDialog.Builder(this)
                    .setTitle(essentialOk ? "Setup done" : "Setup paused")
                    .setMessage(done + "/" + SETUP_STEPS + " steps granted."
                            + (essentialOk
                                ? "\n\nAll essential permissions are on - the guard "
                                  + "can now work. You can finish any skipped steps "
                                  + "any time from Home > Continue setup."
                                : "\n\nSome essential permissions are still missing, "
                                  + "so modes cannot guard properly yet. Tap "
                                  + "Continue setup on Home whenever you are ready."))
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        wizardStep = next;
        showWizardStep();
    }

    private void showWizardStep() {
        if (wizardDialog != null) {
            try { wizardDialog.dismiss(); } catch (Exception ignored) {}
            wizardDialog = null;
        }
        final int step = wizardStep;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), dp(16), dp(20), dp(16));

        text(root, essentialMissing() ? "Setup required" : "Setup",
                24, TEXT, true);
        text(root, "Step " + (step + 1) + " of " + SETUP_STEPS + "  -  "
                + setupDoneCount() + "/" + SETUP_STEPS + " done"
                + (stepEssential(step) ? "  -  essential" : "  -  optional, can skip"),
                14, ACCENT, true);
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < SETUP_STEPS; i++) {
            list.append(stepGranted(i) ? "\u2713" : i == step ? "\u25B6" : "\u25CB")
                .append(" ").append(i + 1).append(". ").append(stepName(i));
            if (i < SETUP_STEPS - 1) list.append("\n");
        }
        text(root, list.toString(), 15, SUB, false);
        text(root, stepName(step), 20, TEXT, true);
        text(root, stepWhy(step), 15, SUB, false);
        if (wizardReturnedUngranted) {
            text(root, "Still not granted. If the toggle was greyed out or you "
                    + "saw \"App was denied access\" / \"Controlled by restricted "
                    + "setting\", Android is blocking this sideloaded app - do "
                    + "the App info step below first, then try again.",
                    15, DANGER, true);
        }
        if (step == STEP_USAGE) {
            text(root, "1) Tap Open Usage access settings, choose Battery Saver "
                    + "Shaon and turn on Usage access.\n"
                    + "2) If the toggle is GREYED OUT / \"Controlled by "
                    + "restricted setting\" / \"App was denied access\": tap "
                    + "Open App info below, then the overflow menu (three dots, "
                    + "top right) > Allow restricted settings > Allow.\n"
                    + "3) Come back here and tap Open Usage access settings "
                    + "again - the toggle will now work. Setup then continues "
                    + "automatically.", 14, WARN, false);
        } else if (step == STEP_DND || step == STEP_WRITE) {
            text(root, "Tap the button, tap Allow on the system screen, then come "
                    + "back - setup continues automatically. If this toggle is "
                    + "greyed out / \"Controlled by restricted setting\", first "
                    + "tap Open App info below > overflow menu (three dots, top "
                    + "right) > Allow restricted settings > Allow, then retry.",
                    14, WARN, false);
        } else if (step == STEP_SHIZUKU) {
            text(root, "Status: " + ForceClose.statusText(this), 15, WARN, true);
            text(root, "Install Shizuku, start it via Wireless debugging (guide "
                    + "below), then grant it permission here.", 14, SUB, false);
        } else {
            text(root, "Tap the button, tap Allow on the system screen, then come "
                    + "back - setup continues automatically.", 14, SUB, false);
        }

        Button primary = pill(root, stepButtonLabel(step), ACCENT, Color.BLACK);
        primary.setTextSize(18);
        primary.setTypeface(Typeface.DEFAULT_BOLD);
        primary.setPadding(dp(16), dp(18), dp(16), dp(18));
        primary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launchStepAction(step); }
        });
        if (step == STEP_USAGE || step == STEP_DND || step == STEP_WRITE) {
            Button appInfo = pill(root,
                    "Open App info (Allow restricted settings)", CARD, TEXT);
            appInfo.setTypeface(Typeface.DEFAULT_BOLD);
            appInfo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    wizardAttempted[step] = true;
                    wizardReturnedUngranted = false;
                    Toast.makeText(MainActivity.this,
                            "Tap the three dots (top right) > Allow restricted "
                                    + "settings > Allow, then come back.",
                            Toast.LENGTH_LONG).show();
                    openAppInfoSettings();
                }
            });
        }
        if (step == STEP_SHIZUKU) {
            Button guide = pill(root, "Shizuku setup guide (Samsung, no PC)",
                    CARD, TEXT);
            guide.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showShizukuGuide(); }
            });
            if (ForceClose.isShizukuInstalled(MainActivity.this)
                    && ForceClose.status(MainActivity.this)
                            != ForceClose.STATUS_NOT_INSTALLED) {
                Button open = pill(root, "Open Shizuku app", CARD, TEXT);
                open.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try {
                            Intent i = getPackageManager().getLaunchIntentForPackage(
                                    ForceClose.SHIZUKU_PKG);
                            if (i != null) startActivity(i);
                        } catch (Exception ignored) {}
                    }
                });
            }
        }
        Button skip = pill(root, stepEssential(step)
                ? "Later (mode guard will not work yet)" : "Skip for now",
                CARD, TEXT);
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                wizardSkipped[step] = true;
                wizardReturnedUngranted = false;
                int next = nextMissingStep(step + 1);
                if (next < 0) {
                    // Reuse the completion path.
                    wizardStep = step;
                    // Pretend-granted scan is done; show summary directly.
                    int done = setupDoneCount();
                    boolean essentialOk = !essentialMissing();
                    closeWizard();
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(essentialOk ? "Setup done" : "Setup paused")
                            .setMessage(done + "/" + SETUP_STEPS + " steps granted."
                                    + (essentialOk
                                        ? "\n\nAll essential permissions are on."
                                        : "\n\nEssential permissions are still "
                                          + "missing. Tap Continue setup on Home "
                                          + "whenever you are ready."))
                            .setPositiveButton("OK", null)
                            .show();
                } else {
                    wizardStep = next;
                    showWizardStep();
                }
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.addView(root);
        wizardDialog = new AlertDialog.Builder(this)
                .setView(scroll)
                .setCancelable(true)
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) {
                        wizardActive = false;
                        wizardDialog = null;
                        refreshChecklist();
                    }
                })
                .create();
        wizardDialog.show();
    }

    private String stepButtonLabel(int step) {
        switch (step) {
            case STEP_NOTIFICATIONS: return "Allow notifications";
            case STEP_USAGE: return "Open Usage access settings";
            case STEP_BATTERY: return "Allow unrestricted battery";
            case STEP_DND: return "Open Do Not Disturb access";
            case STEP_WRITE: return "Open Modify system settings";
            case STEP_INSTALL: return "Allow install unknown apps";
            default: {
                int st = ForceClose.status(this);
                if (st == ForceClose.STATUS_NOT_INSTALLED) return "Install Shizuku";
                if (st == ForceClose.STATUS_NO_PERMISSION) {
                    return "Grant Shizuku permission";
                }
                return "Open Shizuku / grant permission";
            }
        }
    }

    /** App info screen, where Allow restricted settings lives in the
     *  overflow (three dots, top right) menu. */
    private void openAppInfoSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            openSettings(new String[]{Settings.ACTION_APPLICATION_SETTINGS,
                    Settings.ACTION_SETTINGS});
        }
    }

    private void openUsageAccessSettings() {
        Toast.makeText(this,
                "Choose Battery Saver Shaon and turn on Usage access. If greyed "
                        + "out (restricted setting): App info > three dots > "
                        + "Allow restricted settings, then retry.",
                Toast.LENGTH_LONG).show();
        // Package-specific variant first (some phones open our row directly),
        // then the plain list, then Settings.
        try {
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
            return;
        } catch (Exception ignored) {}
        openSettings(new String[]{Settings.ACTION_USAGE_ACCESS_SETTINGS,
                Settings.ACTION_SETTINGS});
    }

    private void launchStepAction(int step) {
        if (step >= 0 && step < SETUP_STEPS) {
            wizardAttempted[step] = true;
            wizardReturnedUngranted = false;
        }
        switch (step) {
            case STEP_NOTIFICATIONS: {
                if (Build.VERSION.SDK_INT >= 33 && !notificationsGranted()) {
                    boolean asked = Prefs.sp(this)
                            .getBoolean("notif_asked", false);
                    if (asked && !shouldShowRequestPermissionRationale(
                            Manifest.permission.POST_NOTIFICATIONS)) {
                        // Permanently denied: system app-notification screen.
                        try {
                            Intent i = new Intent(
                                    Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                            startActivity(i);
                            return;
                        } catch (Exception ignored) {}
                    }
                    Prefs.sp(this).edit().putBoolean("notif_asked", true).apply();
                    requestPermissions(new String[]{
                            Manifest.permission.POST_NOTIFICATIONS}, 71);
                } else {
                    Toast.makeText(this, "Notifications already allowed.",
                            Toast.LENGTH_SHORT).show();
                    if (wizardActive) advanceWizardIfGranted();
                }
                break;
            }
            case STEP_USAGE:
                openUsageAccessSettings();
                break;
            case STEP_BATTERY:
                if (batteryExempt()) {
                    Toast.makeText(this, "Already allowed.", Toast.LENGTH_SHORT).show();
                    if (wizardActive) advanceWizardIfGranted();
                } else {
                    openSettingsUri(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                }
                break;
            case STEP_DND:
                openSettings(new String[]{
                        Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                        Settings.ACTION_SETTINGS});
                break;
            case STEP_WRITE:
                openSettingsUri(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                break;
            case STEP_INSTALL:
                if (Build.VERSION.SDK_INT >= 26) {
                    openSettingsUri(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                }
                break;
            default: { // Shizuku
                int st = ForceClose.status(this);
                if (st == ForceClose.STATUS_NOT_INSTALLED) {
                    openUrl("market://details?id=" + ForceClose.SHIZUKU_PKG,
                            "https://play.google.com/store/apps/details?id="
                                    + ForceClose.SHIZUKU_PKG);
                } else if (!ForceClose.requestPermission(this)) {
                    Toast.makeText(this,
                            "Shizuku is not running yet. Open Shizuku and start it "
                                    + "via Wireless debugging first (see guide).",
                            Toast.LENGTH_LONG).show();
                    try {
                        Intent i = getPackageManager().getLaunchIntentForPackage(
                                ForceClose.SHIZUKU_PKG);
                        if (i != null) startActivity(i);
                    } catch (Exception ignored) {}
                }
                break;
            }
        }
    }

    /** Gate before starting any mode: Usage access is required, battery
     *  optimisation exemption is strongly warned about. */
    private void setupGate(final Runnable proceed) {
        if (!Prefs.hasUsageAccess(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Usage access is required")
                    .setMessage("Without Usage access the saver cannot see which "
                            + "app is in front, so it cannot block or close "
                            + "non-allowed apps - the mode would not really work. "
                            + "Grant it in the guided setup, then start the mode "
                            + "again. If the Usage access toggle is greyed out "
                            + "(\"restricted setting\"), the setup shows the fix: "
                            + "App info > three dots (top right) > Allow "
                            + "restricted settings.\n\n"
                            + "Settings, uninstall, calls and emergency calls are "
                            + "never blocked either way.")
                    .setPositiveButton("Open setup",
                            new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            openSetupWizard(STEP_USAGE);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        if (!batteryExempt() && !batteryWarnAcknowledged) {
            new AlertDialog.Builder(this)
                    .setTitle("Battery optimisation is still on")
                    .setMessage("Samsung may kill the saver service in the "
                            + "background, stopping the mode without warning. "
                            + "Allow unrestricted battery in setup for a stable "
                            + "mode, or start anyway.")
                    .setPositiveButton("Continue setup",
                            new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            openSetupWizard(STEP_BATTERY);
                        }
                    })
                    .setNegativeButton("Start anyway",
                            new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            batteryWarnAcknowledged = true;
                            proceed.run();
                        }
                    })
                    .setNeutralButton("Cancel", null)
                    .show();
            return;
        }
        proceed.run();
    }

    // ------------------------------------------------------------ Start flow
    private void startMode() {
        setupGate(new Runnable() {
            @Override public void run() { startModeInternal(); }
        });
    }

    private void startModeInternal() {
        final int mode = Prefs.selectedMode(this);
        if (mode == Prefs.MODE_GENERAL) {
            doStart(mode);
            return;
        }
        if (mode == Prefs.MODE_SELECTED) {
            if (selectedApps.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setTitle("Choose your apps first")
                        .setMessage("Selected Apps Mode keeps 2-4 chosen apps open and "
                                + "closes everything else. Choose at least 1 app "
                                + "(2-4 recommended) in the Apps tab.")
                        .setPositiveButton("Choose apps", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                editingSelectedApps = true;
                                refreshSelectionTarget();
                                showTab(TAB_APPS);
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                return;
            }
            doStart(mode);
            return;
        }
        if (mode == Prefs.MODE_CUSTOM) {
            if (whitelist.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setTitle("No apps chosen")
                        .setMessage("No app will be able to run (except calls, Settings and "
                                + "emergency calls). Start anyway?")
                        .setPositiveButton("Yes, start", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                askInternetThenStart(mode);
                            }
                        })
                        .setNegativeButton("No, choose apps", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                showTab(TAB_APPS);
                            }
                        })
                        .show();
                return;
            }
            askInternetThenStart(mode);
            return;
        }
        if (mode == Prefs.MODE_INTERNET_WHITELIST && whitelist.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("No apps chosen")
                    .setMessage("In Mode 4 no app will be able to run in the background. Start anyway?")
                    .setPositiveButton("Yes, start", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { doStart(mode); }
                    })
                    .setNegativeButton("No, choose apps", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { showTab(TAB_APPS); }
                    })
                    .show();
            return;
        }
        doStart(mode);
    }

    /** Internet is a separate choice from app choice, with the honest limitation. */
    private void askInternetThenStart(final int mode) {
        setupGate(new Runnable() {
            @Override public void run() { askInternetThenStartInternal(mode); }
        });
    }

    private void askInternetThenStartInternal(final int mode) {
        new AlertDialog.Builder(this)
                .setTitle("What about the internet?")
                .setMessage("This is separate from which apps may run.\n\n"
                        + "- Internet on: chosen apps (e.g. WhatsApp) work online.\n"
                        + "- Internet off: much more battery saved - recommended for Tour / "
                        + "Camera only, since the camera needs no internet.\n\n"
                        + "Honest note: a normal APK cannot switch mobile data, Wi-Fi or Airplane "
                        + "mode itself. If you keep the internet off, use the button on the saver "
                        + "screen to turn off Mobile data and Wi-Fi in Settings (calls still come "
                        + "through). Airplane mode saves the most, but then calls stop too.")
                .setPositiveButton("Keep internet on", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setInternetOn(MainActivity.this, true);
                        doStart(mode);
                    }
                })
                .setNegativeButton("Keep internet off", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setInternetOn(MainActivity.this, false);
                        doStart(mode);
                        Toast.makeText(MainActivity.this,
                                "Use the button on the saver screen to turn off Mobile data and Wi-Fi.",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void doStart(int mode) {
        if (mode == Prefs.MODE_INTERNET_WHITELIST || mode == Prefs.MODE_SELECTED) {
            Prefs.setInternetOn(this, true); // internet stays on in Selected Apps Mode
        }
        if (mode == Prefs.MODE_GENERAL) {
            // Normal use: internet and calls stay on, no black saver screen.
            Prefs.setInternetOn(this, true);
            Prefs.setSelectedMode(this, Prefs.MODE_GENERAL);
            SaverService.start(this, mode);
            Toast.makeText(this,
                    "General Mode is on. Press Home and use any app - only that app will "
                            + "run; leaving an app closes it. Stop it from the notification "
                            + "or here.",
                    Toast.LENGTH_LONG).show();
            updateStatus();
            refreshModeCards();
            return;
        }
        Prefs.setWhitelist(this, whitelist);
        Prefs.setSelectedApps(this, selectedApps);
        SaverService.start(this, mode);
        startActivity(new Intent(this, SaverActivity.class));
        updateStatus();
    }

    // ------------------------------------------------------- Presets / picker
    private boolean isInstalled(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }

    /** Apply a preset: ticks exactly its installed apps (absent ones ignored),
     *  selects Custom mode. With no packages, keeps current ticks (custom). */
    private void applyPreset(String presetName, String... pkgs) {
        // Presets belong to Custom mode; they never touch the separate
        // Selected Apps (max 4) selection.
        editingSelectedApps = false;
        applyingPreset = true;
        try {
            if (pkgs != null && pkgs.length > 0) {
                whitelist.clear();
                for (String pkg : pkgs) if (isInstalled(pkg)) whitelist.add(pkg);
                Prefs.setWhitelist(this, whitelist);
            }
            Prefs.setPresetName(this, presetName);
            Prefs.setSelectedMode(this, Prefs.MODE_CUSTOM);
            refreshModeCards();
        } finally {
            applyingPreset = false;
        }
        refreshSelectionTarget();
    }

    /** Show which selection the Apps tab is editing and sync the ticks. */
    private void refreshSelectionTarget() {
        if (targetSelectedButton != null) {
            targetSelectedButton.setBackground(rounded(
                    editingSelectedApps ? CARD_SELECTED : CARD,
                    editingSelectedApps ? ACCENT : STROKE, 999));
            targetSelectedButton.setTextColor(editingSelectedApps ? ACCENT : TEXT);
        }
        if (targetCustomButton != null) {
            targetCustomButton.setBackground(rounded(
                    !editingSelectedApps ? CARD_SELECTED : CARD,
                    !editingSelectedApps ? ACCENT : STROKE, 999));
            targetCustomButton.setTextColor(!editingSelectedApps ? ACCENT : TEXT);
        }
        applyingPreset = true;
        try {
            Set<String> active = editingSelectedApps ? selectedApps : whitelist;
            for (AppEntry e : appEntries) {
                if (e.check != null) e.check.setChecked(active.contains(e.pkg));
            }
        } finally {
            applyingPreset = false;
        }
        updateCount();
    }

    private void updateCount() {
        if (countView != null) {
            if (editingSelectedApps) {
                countView.setText(selectedApps.size() + "/" + Prefs.MAX_SELECTED_APPS
                        + " selected - these apps stay open, everything else stays closed");
            } else {
                countView.setText("Allowed apps: " + whitelist.size()
                        + (Prefs.presetName(this).length() > 0
                                ? "  -  Preset: " + Prefs.presetName(this) : ""));
            }
        }
        updateStatus();
    }

    private void filterAppList(String query) {
        String q = query.trim().toLowerCase();
        for (AppEntry e : appEntries) {
            boolean show = q.length() == 0
                    || e.label.toLowerCase().contains(q)
                    || e.pkg.toLowerCase().contains(q);
            if (e.row != null) e.row.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private void loadAppList() {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<AppEntry> apps = new ArrayList<AppEntry>();
                try {
                    PackageManager pm = getPackageManager();
                    Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                    List<ResolveInfo> infos = pm.queryIntentActivities(main, 0);
                    Set<String> seen = new HashSet<String>();
                    Set<String> never = Prefs.neverBlockPackages(MainActivity.this);
                    for (ResolveInfo ri : infos) {
                        if (ri.activityInfo == null) continue;
                        String pkg = ri.activityInfo.packageName;
                        if (pkg.equals(getPackageName()) || seen.contains(pkg)) continue;
                        // Settings/launcher/dialer etc. are always allowed; no tick needed.
                        if (never.contains(pkg)) continue;
                        // Include user-facing system apps too (Samsung Camera, Gallery):
                        // the user must be able to choose them, e.g. Tour = Camera only.
                        seen.add(pkg);
                        AppEntry e = new AppEntry();
                        e.pkg = pkg;
                        e.label = pkg;
                        try { e.label = ri.loadLabel(pm).toString(); } catch (Exception ignored) {}
                        if (Prefs.isSystemApp(MainActivity.this, pkg)) {
                            e.label = e.label + " (system app)";
                        }
                        try { e.icon = pm.getApplicationIcon(pkg); } catch (Exception ignored) {}
                        apps.add(e);
                    }
                    Collections.sort(apps, new Comparator<AppEntry>() {
                        @Override public int compare(AppEntry a, AppEntry b) {
                            return a.label.compareToIgnoreCase(b.label);
                        }
                    });
                } catch (Exception ignored) {}
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        appListLayout.removeAllViews();
                        appEntries.clear();
                        if (apps.isEmpty()) {
                            text(appListLayout, "No apps found.", 15, SUB, false);
                            return;
                        }
                        for (final AppEntry e : apps) {
                            LinearLayout row = new LinearLayout(MainActivity.this);
                            row.setOrientation(LinearLayout.HORIZONTAL);
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(dp(6), dp(8), dp(6), dp(8));
                            row.setClickable(true);
                            if (e.icon != null) {
                                ImageView iv = new ImageView(MainActivity.this);
                                iv.setImageDrawable(e.icon);
                                LinearLayout.LayoutParams ip =
                                        new LinearLayout.LayoutParams(dp(40), dp(40));
                                ip.setMargins(0, 0, dp(12), 0);
                                iv.setLayoutParams(ip);
                                row.addView(iv);
                            }
                            LinearLayout col = new LinearLayout(MainActivity.this);
                            col.setOrientation(LinearLayout.VERTICAL);
                            col.setLayoutParams(new LinearLayout.LayoutParams(0,
                                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                            row.addView(col);
                            text(col, e.label, 16, TEXT, false);
                            text(col, e.pkg, 12, SUB, false);
                            final CheckBox cb = new CheckBox(MainActivity.this);
                            cb.setChecked((editingSelectedApps ? selectedApps : whitelist)
                                    .contains(e.pkg));
                            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                                    if (applyingPreset) return;
                                    if (editingSelectedApps) {
                                        if (checked) {
                                            if (!selectedApps.contains(e.pkg)
                                                    && selectedApps.size()
                                                            >= Prefs.MAX_SELECTED_APPS) {
                                                // Revert the tick: maximum 4 apps.
                                                applyingPreset = true;
                                                b.setChecked(false);
                                                applyingPreset = false;
                                                Toast.makeText(MainActivity.this,
                                                        "Maximum 4 apps can stay open. "
                                                                + "Deselect one app first, "
                                                                + "then choose another.",
                                                        Toast.LENGTH_LONG).show();
                                                updateCount();
                                                return;
                                            }
                                            selectedApps.add(e.pkg);
                                        } else {
                                            selectedApps.remove(e.pkg);
                                        }
                                        Prefs.setSelectedApps(MainActivity.this, selectedApps);
                                    } else {
                                        if (checked) whitelist.add(e.pkg);
                                        else whitelist.remove(e.pkg);
                                        Prefs.setWhitelist(MainActivity.this, whitelist);
                                        Prefs.setPresetName(MainActivity.this, "Custom choice");
                                    }
                                    updateCount();
                                }
                            });
                            row.addView(cb);
                            row.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    cb.setChecked(!cb.isChecked());
                                }
                            });
                            e.check = cb;
                            e.row = row;
                            appEntries.add(e);
                            appListLayout.addView(row);
                        }
                        refreshSelectionTarget();
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------------------------ Misc
    private void clearDeviceOwner() {
        try {
            SaverService.stop(this);
            SaverService.unsuspendAll(this);
            Prefs.setDeviceOwnerSuspensionEnabled(this, false);
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            if (dpm != null && dpm.isDeviceOwnerApp(getPackageName())) {
                dpm.clearDeviceOwnerApp(getPackageName());
                Toast.makeText(this, "Device Owner removed. The app can now be uninstalled.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this,
                        "This app is not Device Owner; nothing to remove. Settings restored.",
                        Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not remove Device Owner: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
        updateStatus();
    }

    private void openSettings(String[] actions) {
        for (String a : actions) {
            try {
                Intent i = new Intent(a);
                i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) {}
        }
        Toast.makeText(this, "Could not open Settings", Toast.LENGTH_SHORT).show();
    }

    private void openSettingsUri(String action) {
        try {
            Intent i = new Intent(action, Uri.parse("package:" + getPackageName()));
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            openSettings(new String[]{Settings.ACTION_SETTINGS});
        }
    }
}
