package pt.alexmol.fluencezespy;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The part of the settings for the connection to the ELM327: Bluetooth, Bluetooth LE or WLAN, the test of it and, in
 * debug builds, the scan of the ECUs.
 */
class ConnectionSettings {

    private static final String TAG = "ConnectionSettings";
    private static final int GREY = 0xFF444444;
    private static final int GREEN = 0xFF1B5E20;
    private static final int RED = 0xFFB71C1C;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final AppCompatActivity activity;
    private final int requestLocalNetwork;
    private final Runnable askForBluetooth;
    private final Runnable onNewFile;

    private final RadioButton wlanButton;
    private final RadioButton bleButton;
    private final BleSelection ble;
    private final EditText host;
    private final EditText port;
    private final Button testButton;
    private final Button scanButton;
    private final TextView result;
    private final TableLayout scanResult;

    //main thread only
    private ElmTransport testing;       //null while no test or scan is running
    private int test = 0;               //counts, so that the result of an old test is not shown

    //askForBluetooth: asks for the permission if it is missing, onNewFile: a scan has written its log
    ConnectionSettings(AppCompatActivity activity, Bundle state, int requestLocalNetwork, int requestBle,
                       Runnable askForBluetooth, Runnable onNewFile) {
        this.activity = activity;
        this.requestLocalNetwork = requestLocalNetwork;
        this.askForBluetooth = askForBluetooth;
        this.onNewFile = onNewFile;
        wlanButton = activity.findViewById(R.id.connectionWlan);
        bleButton = activity.findViewById(R.id.connectionBle);
        host = activity.findViewById(R.id.wlanHost);
        port = activity.findViewById(R.id.wlanPort);
        testButton = activity.findViewById(R.id.connectionTest);
        scanButton = activity.findViewById(R.id.ecuScan);
        result = activity.findViewById(R.id.connectionResult);
        scanResult = activity.findViewById(R.id.ecuScanResult);

        //otherwise the system restores what was entered
        if (state == null) {
            ElmConnection connection = ElmConnection.load(activity);
            ((RadioButton) activity.findViewById(connection.wlan ? R.id.connectionWlan
                    : connection.ble ? R.id.connectionBle : R.id.connectionBluetooth))
                    .setChecked(true);
            host.setText(connection.host);
            port.setText(String.valueOf(connection.port));
        }
        ble = new BleSelection(activity, state, requestBle, this::stopTest, () -> show(RED, activity.getString(
                activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
                        ? R.string.pse_turnon_bt : R.string.no_bt_support)));
        ((RadioGroup) activity.findViewById(R.id.connectionType)).setOnCheckedChangeListener((group, id) -> {
            stopTest();
            showType();
            if (isWlan()) askForLocalNetwork();
            else if (isBle()) ble.askIfClear();
            else askForBluetooth.run();
        });
        testButton.setOnClickListener(view -> start(false));
        scanButton.setOnClickListener(view -> start(true));
        scanButton.setVisibility(BuildConfig.DEBUG ? View.VISIBLE : View.GONE);
        showType();
    }

    boolean isWlan() {
        return wlanButton.isChecked();
    }

    boolean isBle() {
        return bleButton.isChecked();
    }

    void onResume() {
        ble.showState();
    }

    void onBlePermissionResult(int[] results) {
        ble.onPermissionResult(results);
    }

    void saveState(Bundle state) {
        ble.saveState(state);
    }

    private void showType() {
        boolean wlan = isWlan();
        int classic = wlan || isBle() ? View.GONE : View.VISIBLE;
        activity.findViewById(R.id.bleSettings).setVisibility(isBle() ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.wlanSettings).setVisibility(wlan ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.textViewBluetoothDevice).setVisibility(classic);
        activity.findViewById(R.id.bluetoothDeviceList).setVisibility(classic);
    }

    //Android 17 protects the devices in the local network
    private void askForLocalNetwork() {
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(activity,
                Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity,
                    new String[]{Manifest.permission.ACCESS_LOCAL_NETWORK}, requestLocalNetwork);
        }
    }

    //marks wrong entries
    private boolean isValid() {
        boolean hostValid = ElmConnection.isHost(hostText());
        boolean portValid = ElmConnection.port(portText()) != -1;
        host.setError(hostValid ? null : activity.getString(R.string.wlan_host_invalid));
        port.setError(portValid ? null : activity.getString(R.string.wlan_port_invalid));
        if (!hostValid) host.requestFocus();
        else if (!portValid) port.requestFocus();
        return hostValid && portValid;
    }

    private String hostText() {
        return host.getText().toString().trim();
    }

    private String portText() {
        return port.getText().toString().trim();
    }

    //returns false if WLAN is chosen and its address can not be saved
    boolean save(SharedPreferences.Editor editor) {
        boolean valid = isValid();
        if (isWlan() && !valid) return false;
        editor.putBoolean(ElmConnection.SETTING_WLAN, isWlan());
        editor.putBoolean(ElmConnection.SETTING_BLE, isBle());
        ble.save(editor);
        if (valid) {
            editor.putString(ElmConnection.SETTING_HOST, hostText());
            editor.putInt(ElmConnection.SETTING_PORT, ElmConnection.port(portText()));
        }
        return true;
    }


    //****************************************************************************************
    // Test and scan
    //****************************************************************************************

    private void start(boolean scan) {
        //of an earlier test
        result.setVisibility(View.GONE);
        scanResult.setVisibility(View.GONE);
        ElmTransport transport;
        String name;
        boolean simulation = scan && ElmSimulation.AVAILABLE
                && ((CheckBox) activity.findViewById(R.id.checkBoxSimulation)).isChecked();
        if (simulation) {
            name = "SIMULATION";
            transport = new SimulatedElmTransport();
        }
        else if (isWlan()) {
            if (!isValid()) return;
            askForLocalNetwork();
            name = hostText();
            transport = new WlanElmTransport(WlanElmTransport.findWlan(activity), name, ElmConnection.port(portText()));
        }
        else {
            if (!PermissionHelper.hasBluetoothConnect(activity)) {
                askForBluetooth.run();
                return;
            }
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                show(RED, activity.getString(R.string.pse_turnon_bt));
                return;
            }
            if (isBle()) {
                if (ble.address() == null) {
                    show(RED, activity.getString(R.string.connection_no_device));
                    return;
                }
                name = ble.name();
                transport = new BleElmTransport(new GattBleLink(activity.getApplicationContext(), adapter, ble.address(), true));
                run(transport, name, scan, false);
                return;
            }
            Object device = ((Spinner) activity.findViewById(R.id.bluetoothDeviceList)).getSelectedItem();
            if (device == null) {
                show(RED, activity.getString(R.string.connection_no_device));
                return;
            }
            String[] parts = device.toString().split("\n");
            name = parts[0].trim();
            try {
                transport = new BluetoothElmTransport(adapter.getRemoteDevice(parts[1].trim()));
            }
            catch (IOException e) {
                Log.w(TAG, "No socket", e);
                show(RED, activity.getString(R.string.connection_failed_bluetooth));
                return;
            }
        }
        run(transport, name, scan, simulation);
    }

    private void run(ElmTransport transport, String name, boolean scan, boolean simulation) {
        testing = transport;
        testButton.setEnabled(false);
        scanButton.setEnabled(false);
        show(GREY, activity.getString(R.string.connection_testing));
        final int number = ++test;
        final String type = isWlan() ? "WLAN" : isBle() ? "Bluetooth LE" : "Bluetooth";
        //as shown, the settings may not be saved yet
        final boolean logging = ((CheckBox) activity.findViewById(R.id.checkBoxTrafficLog)).isChecked();
        if (scan) runWhenFree(() -> scan(transport, name, simulation ? "SIMULATION" : type, logging, number), "ECU scan", number, 100);
        else runWhenFree(() -> test(transport, name, type, number), "ELM327 test", number, 100);
    }

    //the task of the main page may still be closing its connection, an adapter only takes one
    private void runWhenFree(Runnable action, String thread, int number, int tries) {
        if (number != test) return;
        if (ElmService.isRunning() && tries > 0) {
            MAIN.postDelayed(() -> runWhenFree(action, thread, number, tries - 1), 100);
            return;
        }
        new Thread(action, thread).start();
    }

    //on its own thread
    private void test(ElmTransport transport, String name, String type, int number) {
        final Context context = activity.getApplicationContext();
        int colour = RED;
        String text;
        try {
            ElmCheck check = ElmCheck.run(transport);
            text = problem(context, name, check.version, check.isSupported());
            if (text == null) {
                colour = GREEN;
                text = context.getString(R.string.connection_ok, name, check.version)
                        + (check.voltage == null ? "" : ", " + check.voltage + " V");
            }
        }
        catch (IOException | RuntimeException e) {
            Log.w(TAG, "Test failed", e);
            text = failure(context, type, e);
        }
        finish(number, colour, text, null);
    }

    //on its own thread
    private void scan(ElmTransport transport, String name, String type, boolean logging, int number) {
        final Context context = activity.getApplicationContext();
        ElmTrafficLog log = !logging ? null : ElmTrafficLog.start(context, type + ", ECU scan");
        final boolean[] started = {false};
        EcuScan scan = null;
        int colour = RED;
        String text;
        String logged = null;
        try {
            scan = EcuScan.run(log == null ? transport : new LoggingElmTransport(transport, log), (done, total) -> {
                started[0] = true;
                final String state = context.getString(done < total ? R.string.scan_running : R.string.scan_reading, done + 1, total);
                MAIN.post(() -> {
                    if (number == test) show(GREY, state);
                });
            });
            text = problem(context, name, scan.version, scan.isSupported());
            //the name may be the address
            logged = problem(context, "the adapter", scan.version, scan.isSupported());
            if (text != null) scan = null;
            else {
                if (scan.answered() > 0) colour = GREEN;
                text = context.getString(scan.answered() > 0 ? R.string.scan_ok : R.string.scan_nothing,
                        scan.answered(), scan.answers.size()) + (scan.voltage == null ? "" : ", " + scan.voltage + " V");
            }
        }
        catch (IOException | RuntimeException e) {
            Log.w(TAG, "Scan failed", e);
            text = started[0] ? context.getString(R.string.scan_aborted) : failure(context, type, e);
        }
        List<String[]> rows = scan == null ? null : rows(context, scan);
        if (log != null) {
            log.note(logged != null ? logged : text);
            if (rows != null) for (String[] row : rows) log.note(row[0] + " | " + row[1] + " | " + row[2]);
            log.close();
        }
        finish(number, colour, text, rows);
    }

    private static String failure(Context context, String type, Exception e) {
        return context.getString(e instanceof BlePairingException ? R.string.connection_not_paired
                : type.equals("WLAN") ? R.string.connection_failed_wlan : R.string.connection_failed_bluetooth);
    }

    //null if the adapter works with the app
    private static String problem(Context context, String name, String version, boolean supported) {
        if (version == null) return context.getString(R.string.connection_no_elm, name);
        return supported ? null : context.getString(R.string.connection_old_elm, name, version);
    }

    private void finish(int number, int colour, String text, List<String[]> rows) {
        MAIN.post(() -> {
            if (number != test) return;
            testing = null;
            testButton.setEnabled(true);
            scanButton.setEnabled(true);
            show(colour, text);
            if (rows != null) showRows(rows);
            onNewFile.run();
        });
    }

    //address, name and result of what was found, the last row spans all columns
    private static List<String[]> rows(Context context, EcuScan scan) {
        List<String[]> rows = new ArrayList<>();
        List<String> silent = new ArrayList<>();
        int asked = 0;
        int read = 0;
        for (EcuScan.Answer answer : scan.answers) {
            asked += answer.valuesAsked;
            read += answer.valuesRead;
            if (answer.state == EcuScan.State.SILENT) silent.add(answer.address.name);
            else rows.add(new String[]{answer.address.request + " / " + answer.address.response, answer.address.name,
                    answer.part != null ? answer.part : context.getString(answer.state == EcuScan.State.REFUSED
                            ? R.string.scan_refused : R.string.scan_answered)});
        }
        String functional = scan.functional == null ? context.getString(R.string.scan_not_possible)
                : scan.functional.isEmpty() ? context.getString(R.string.scan_no_answer)
                : android.text.TextUtils.join(", ", scan.functional);
        rows.add(new String[]{"7DF", context.getString(R.string.scan_broadcast), functional});
        rows.add(new String[]{context.getString(R.string.scan_frames),
                context.getString(R.string.scan_ids, scan.frames.size()),
                (scan.frames.contains("1F8") ? "\u2713" : "\u2715") + " 1F8, "
                        + (scan.frames.contains("42E") ? "\u2713" : "\u2715") + " 42E"});
        if (asked > 0) rows.add(new String[]{context.getString(R.string.scan_values),
                context.getString(R.string.scan_requests), context.getString(R.string.scan_read, read, asked)});
        if (!silent.isEmpty()) rows.add(new String[]{context.getString(R.string.scan_silent),
                android.text.TextUtils.join(", ", silent), ""});
        return rows;
    }

    private void showRows(List<String[]> rows) {
        scanResult.removeAllViews();
        for (String[] texts : rows) {
            TableRow row = new TableRow(activity);
            for (int i = 0; i < 3; i++) {
                boolean wide = i == 1 && texts[2].isEmpty();
                TextView view = new TextView(activity);
                view.setText(texts[i]);
                view.setTextColor(i == 2 ? GREY : 0xFF000000);
                view.setTextSize(13);
                view.setPadding(0, 6, 12, 6);
                TableRow.LayoutParams params = new TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, wide ? 7 : i == 0 ? 3 : 3.5f);
                row.addView(view, params);
                if (wide) break;
            }
            scanResult.addView(row);
        }
        scanResult.setVisibility(View.VISIBLE);
    }

    //also when the settings are left, so that the adapter is free for the main page
    void stopTest() {
        test++;
        final ElmTransport transport = testing;
        testing = null;
        testButton.setEnabled(true);
        scanButton.setEnabled(true);
        result.setVisibility(View.GONE);
        scanResult.setVisibility(View.GONE);
        if (transport == null) return;
        //not on the main thread, which must not use the network
        new Thread(() -> {
            try {
                transport.close();
            }
            catch (IOException e) {
                Log.w(TAG, "Not closed", e);
            }
        }).start();
    }

    //when the settings are left
    void onStop() {
        stopTest();
        ble.close();
    }

    private void show(int colour, String text) {
        result.setText(text);
        result.setTextColor(colour);
        result.setVisibility(View.VISIBLE);
    }
}
