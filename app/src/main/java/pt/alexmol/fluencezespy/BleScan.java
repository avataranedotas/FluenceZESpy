package pt.alexmol.fluencezespy;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;

import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;

import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Searches for Bluetooth LE devices nearby. */
class BleScan {

    //"Nearby devices" since Android 12. Before, the system only allows it with the location.
    static String[] permissions() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    static boolean isAllowed(Context context) {
        for (String permission : permissions()) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    //without it Android 11 and older find nothing, and do not tell why
    static boolean isLocationMissing(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false;
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return manager == null || !LocationManagerCompat.isLocationEnabled(manager);
    }

    //Reports all devices to the callback until the result is called. Null if the search is not possible.
    static Runnable start(Context context, BluetoothAdapter adapter, ScanCallback callback) {
        return start(context, adapter, null, callback);
    }

    //filter: null for all devices
    @SuppressLint("MissingPermission")
    private static Runnable start(Context context, BluetoothAdapter adapter, ScanFilter filter, ScanCallback callback) {
        if (adapter == null || !isAllowed(context) || isLocationMissing(context)) return null;
        BluetoothLeScanner scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) return null;
        ScanSettings settings = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
        try {
            scanner.startScan(filter == null ? null : Collections.singletonList(filter), settings, callback);
        }
        catch (IllegalStateException e) {
            //Bluetooth was just turned off
            return null;
        }
        return () -> {
            try {
                scanner.stopScan(callback);
            }
            catch (IllegalStateException | SecurityException e) {
                //Bluetooth was turned off or the permission taken away, both end the search
            }
        };
    }

    //Waits for the device with this address. Null if it was not found, or if the search is not possible.
    static BluetoothDevice find(Context context, BluetoothAdapter adapter, String address, long millis) {
        final BluetoothDevice[] found = {null};
        final CountDownLatch end = new CountDownLatch(1);
        ScanCallback callback = new ScanCallback() {
            @Override
            public void onScanResult(int callbackType, ScanResult result) {
                found[0] = result.getDevice();
                end.countDown();
            }

            @Override
            public void onScanFailed(int errorCode) {
                end.countDown();
            }
        };
        ScanFilter filter = new ScanFilter.Builder().setDeviceAddress(address).build();
        Runnable stop = start(context, adapter, filter, callback);
        if (stop == null) return null;
        try {
            end.await(millis, TimeUnit.MILLISECONDS);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        finally {
            stop.run();
        }
        return found[0];
    }
}
