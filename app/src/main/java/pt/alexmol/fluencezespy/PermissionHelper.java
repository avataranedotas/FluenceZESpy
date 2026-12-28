package pt.alexmol.fluencezespy;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

/**
 * Checks for the runtime permissions used by the app.
 */
class PermissionHelper {

    // Needed since Android 12 to list paired devices, to connect and to ask for Bluetooth to be enabled
    static boolean hasBluetoothConnect(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Needed since Android 13 to show the "Running in background" notification
    static boolean hasPostNotifications(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    // The system stops showing its own dialog after repeated denials, so offer the way to the app settings
    static void showBluetoothDenied(Activity activity) {
        showDenied(activity, R.string.bt_permission_title, R.string.bt_permission_denied);
    }

    static void showDenied(final Activity activity, int title, int message) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.bt_permission_open_settings, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int id) {
                        activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", activity.getPackageName(), null)));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
