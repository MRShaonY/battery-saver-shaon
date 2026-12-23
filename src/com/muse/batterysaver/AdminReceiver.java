package com.muse.batterysaver;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** Device-admin receiver. Only relevant for the optional, off-by-default
 *  Device Owner suspension feature. Normal use never needs this. */
public class AdminReceiver extends DeviceAdminReceiver {
    @Override public void onEnabled(Context context, Intent intent) {
        Toast.makeText(context, "Battery Saver Shaon device admin enabled", Toast.LENGTH_SHORT).show();
    }

    @Override public void onDisabled(Context context, Intent intent) {
        // If admin/owner is removed, make sure nothing stays suspended or changed.
        SaverService.unsuspendAll(context);
        SettingsRestorer.restore(context);
        Prefs.setMode(context, Prefs.MODE_OFF);
        Toast.makeText(context,
                "Battery Saver Shaon device admin disabled; all settings restored",
                Toast.LENGTH_LONG).show();
    }
}
