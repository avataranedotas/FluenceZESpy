package pt.alexmol.fluencezespy;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The choice of a Bluetooth LE adapter in the settings: the chosen one, the permission and the search. */
class BleSelection {

    private static final String STATE_ADDRESS = "bleAddress";
    private static final String STATE_NAME = "bleName";
    private static final long SEARCH_MILLIS = 10000;
    private static final int[] BARS = {R.id.bleBar1, R.id.bleBar2, R.id.bleBar3, R.id.bleBar4};

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final AppCompatActivity activity;
    private final int requestPermission;
    private final Runnable beforeSearch;
    private final Runnable onBluetoothOff;

    private final TextView chosen;
    private final TextView chosenHint;
    private final TextView warning;
    private final Button allow;

    private String address;     //null = none chosen yet
    private String name;

    //of the search, main thread only
    private final BleDeviceList devices = new BleDeviceList();
    private final Map<String, View> rows = new HashMap<>();
    private List<String> shown = new ArrayList<>();
    private AlertDialog dialog;
    private Runnable stopScan;  //null while no search is running
    private final Runnable endOfSearch = this::stopSearch;

    //beforeSearch: frees the adapter, which is not found while it is connected
    BleSelection(AppCompatActivity activity, Bundle state, int requestPermission, Runnable beforeSearch,
                 Runnable onBluetoothOff) {
        this.activity = activity;
        this.requestPermission = requestPermission;
        this.beforeSearch = beforeSearch;
        this.onBluetoothOff = onBluetoothOff;
        chosen = activity.findViewById(R.id.bleName);
        chosenHint = activity.findViewById(R.id.bleNameHint);
        warning = activity.findViewById(R.id.bleWarning);
        allow = activity.findViewById(R.id.bleAllow);
        if (state != null) {
            address = state.getString(STATE_ADDRESS);
            name = state.getString(STATE_NAME);
        }
        else {
            ElmConnection connection = ElmConnection.load(activity);
            address = connection.bleAddress;
            name = connection.bleName;
        }
        activity.findViewById(R.id.bleDevice).setOnClickListener(view -> search());
        allow.setOnClickListener(view -> allow());
        showState();
    }

    String address() {
        return address;
    }

    String name() {
        return name == null ? address : name;
    }

    void save(SharedPreferences.Editor editor) {
        if (address == null) return;
        editor.putString(ElmConnection.SETTING_BLE_ADDRESS, address);
        editor.putString(ElmConnection.SETTING_BLE_NAME, name);
    }

    void saveState(Bundle state) {
        state.putString(STATE_ADDRESS, address);
        state.putString(STATE_NAME, name);
    }

    //the permission may have been changed meanwhile
    void showState() {
        chosen.setText(address == null ? activity.getString(R.string.ble_none) : name());
        chosenHint.setText(address == null ? R.string.ble_tap_to_search : R.string.ble_tap_to_change);
        boolean allowed = BleScan.isAllowed(activity);
        boolean off = allowed && BleScan.isLocationMissing(activity);
        warning.setText(off ? R.string.ble_location_off : Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? R.string.ble_permission_nearby : R.string.ble_permission_location);
        allow.setText(off ? R.string.ble_location_settings : R.string.ble_allow);
        warning.setVisibility(allowed && !off ? View.GONE : View.VISIBLE);
        allow.setVisibility(warning.getVisibility());
    }


    //****************************************************************************************
    // Permission
    //****************************************************************************************

    //older versions first need the explanation why it is about the location
    void askIfClear() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !BleScan.isAllowed(activity)) allow();
    }

    private void allow() {
        if (!BleScan.isAllowed(activity)) {
            ActivityCompat.requestPermissions(activity, BleScan.permissions(), requestPermission);
            return;
        }
        try {
            activity.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        }
        catch (ActivityNotFoundException e) {
            //the text above says what to do
            allow.setVisibility(View.GONE);
        }
    }

    void onPermissionResult(int[] results) {
        showState();
        //empty if the user did not decide
        if (results.length == 0 || BleScan.isAllowed(activity)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PermissionHelper.showBluetoothDenied(activity);
        //the system no longer asks
        else if (!ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)) {
            PermissionHelper.showDenied(activity, R.string.ble_location_title, R.string.ble_permission_location);
        }
    }


    //****************************************************************************************
    // Search
    //****************************************************************************************

    private void search() {
        if (dialog != null) return;
        if (!BleScan.isAllowed(activity) || BleScan.isLocationMissing(activity)) {
            allow();
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()
                || !activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            onBluetoothOff.run();
            return;
        }
        beforeSearch.run();
        View content = activity.getLayoutInflater().inflate(R.layout.ble_devices, null);
        dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.ble_search_title)
                .setView(content)
                .setPositiveButton(R.string.ble_search_again, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnDismissListener(closed -> {
            stopSearch();
            dialog = null;
        });
        dialog.show();
        //does not close the dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> startSearch());
        startSearch();
    }

    private void startSearch() {
        stopSearch();
        devices.clear();
        rows.clear();
        shown = null;
        stopScan = BleScan.start(activity, BluetoothAdapter.getDefaultAdapter(), new ScanCallback() {
            @Override
            public void onScanResult(int callbackType, ScanResult result) {
                //a late one of a search that has ended is welcome as long as the dialog is there
                if (dialog == null) return;
                add(result);
                showDevices();
            }

            @Override
            public void onScanFailed(int errorCode) {
                if (dialog == null) return;
                stopSearch();
                showNote(activity.getString(R.string.ble_search_failed));
            }
        });
        if (stopScan == null) {
            showDevices();
            showNote(activity.getString(R.string.ble_search_failed));
            return;
        }
        MAIN.postDelayed(endOfSearch, SEARCH_MILLIS);
        dialog.findViewById(R.id.bleProgress).setVisibility(View.VISIBLE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        showDevices();
    }

    private void stopSearch() {
        MAIN.removeCallbacks(endOfSearch);
        if (stopScan == null) return;
        stopScan.run();
        stopScan = null;
        if (dialog == null) return;
        //keeps its place, so that nothing moves
        dialog.findViewById(R.id.bleProgress).setVisibility(View.INVISIBLE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
        showDevices();
    }

    //also when the settings are left
    void close() {
        if (dialog != null) dialog.dismiss();
    }

    @SuppressLint("MissingPermission")  //only while it is granted
    private void add(ScanResult result) {
        BluetoothDevice device = result.getDevice();
        ScanRecord record = result.getScanRecord();
        String name = record == null ? null : record.getDeviceName();
        List<UUID> services = new ArrayList<>();
        if (record != null && record.getServiceUuids() != null) {
            for (ParcelUuid service : record.getServiceUuids()) services.add(service.getUuid());
        }
        devices.add(device.getAddress(), name == null ? device.getName() : name, result.getRssi(),
                device.getBondState() == BluetoothDevice.BOND_BONDED, services);
    }

    private void showDevices() {
        List<BleDeviceList.Device> likely = devices.likely();
        List<BleDeviceList.Device> others = devices.others();

        List<String> order = new ArrayList<>();
        for (BleDeviceList.Device device : likely) order.add(device.address);
        order.add("");
        for (BleDeviceList.Device device : others) order.add(device.address);
        //only if something was added, a row must not vanish while it is touched
        if (!order.equals(shown)) {
            shown = order;
            fill(R.id.bleLikely, R.id.bleLikelyTitle, likely);
            fill(R.id.bleOthers, R.id.bleOthersTitle, others);
        }
        for (BleDeviceList.Device device : likely) showRow(device);
        for (BleDeviceList.Device device : others) showRow(device);

        int hidden = devices.withoutName();
        String note = "";
        if (likely.isEmpty() && stopScan == null) note = activity.getString(R.string.ble_nothing_found);
        if (hidden > 0) {
            note += (note.isEmpty() ? "" : "\n") + activity.getResources().getQuantityString(R.plurals.ble_hidden, hidden, hidden);
        }
        showNote(note);
    }

    private void showNote(String text) {
        TextView note = dialog.findViewById(R.id.bleNote);
        if (!text.contentEquals(note.getText())) note.setText(text);
        note.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void fill(int list, int title, List<BleDeviceList.Device> found) {
        ViewGroup group = dialog.findViewById(list);
        dialog.findViewById(title).setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
        group.removeAllViews();
        for (BleDeviceList.Device device : found) {
            View row = rows.get(device.address);
            if (row == null) {
                row = activity.getLayoutInflater().inflate(R.layout.ble_device, group, false);
                row.setOnClickListener(view -> choose(device));
                rows.put(device.address, row);
            }
            //it may have been in the other list
            else if (row.getParent() != null) ((ViewGroup) row.getParent()).removeView(row);
            group.addView(row);
        }
    }

    private void showRow(BleDeviceList.Device device) {
        View row = rows.get(device.address);
        int bars = device.bars();
        int signal = bars == 4 ? R.string.ble_signal_strong : bars == 1 ? R.string.ble_signal_weak
                : R.string.ble_signal_medium;
        String hint = activity.getString(device.paired ? R.string.ble_paired : signal);
        if (devices.needsAddress(device)) hint += ", " + device.address;
        ((TextView) row.findViewById(R.id.bleRowName))
                .setText(device.name == null ? activity.getString(R.string.ble_no_name) : device.name);
        ((TextView) row.findViewById(R.id.bleRowHint)).setText(hint);
        row.findViewById(R.id.bleRowSignal).setContentDescription(activity.getString(signal));
        for (int i = 0; i < BARS.length; i++) row.findViewById(BARS[i]).setAlpha(i < bars ? 1 : 0.2f);
    }

    private void choose(BleDeviceList.Device device) {
        address = device.address;
        name = device.name;
        showState();
        close();
    }
}
