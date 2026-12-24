package pt.alexmol.fluencezespy;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;

/**
 * The part of the settings for the connection to the ELM327: Bluetooth or WLAN, and the test of it.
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

    private final RadioButton wlanButton;
    private final EditText host;
    private final EditText port;
    private final Button testButton;
    private final TextView result;

    //main thread only
    private ElmTransport testing;       //null while no test is running
    private int test = 0;               //counts, so that the result of an old test is not shown

    //askForBluetooth: asks for the permission if it is missing
    ConnectionSettings(AppCompatActivity activity, boolean newlyOpened, int requestLocalNetwork, Runnable askForBluetooth) {
        this.activity = activity;
        this.requestLocalNetwork = requestLocalNetwork;
        this.askForBluetooth = askForBluetooth;
        wlanButton = activity.findViewById(R.id.connectionWlan);
        host = activity.findViewById(R.id.wlanHost);
        port = activity.findViewById(R.id.wlanPort);
        testButton = activity.findViewById(R.id.connectionTest);
        result = activity.findViewById(R.id.connectionResult);

        //otherwise the system restores what was entered
        if (newlyOpened) {
            ElmConnection connection = ElmConnection.load(activity);
            ((RadioButton) activity.findViewById(connection.wlan ? R.id.connectionWlan : R.id.connectionBluetooth))
                    .setChecked(true);
            host.setText(connection.host);
            port.setText(String.valueOf(connection.port));
        }
        ((RadioGroup) activity.findViewById(R.id.connectionType)).setOnCheckedChangeListener((group, id) -> {
            stopTest();
            showType();
            if (isWlan()) askForLocalNetwork();
            else askForBluetooth.run();
        });
        testButton.setOnClickListener(view -> startTest());
        showType();
    }

    boolean isWlan() {
        return wlanButton.isChecked();
    }

    private void showType() {
        boolean wlan = isWlan();
        activity.findViewById(R.id.wlanSettings).setVisibility(wlan ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.textViewBluetoothDevice).setVisibility(wlan ? View.GONE : View.VISIBLE);
        activity.findViewById(R.id.bluetoothDeviceList).setVisibility(wlan ? View.GONE : View.VISIBLE);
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
        if (valid) {
            editor.putString(ElmConnection.SETTING_HOST, hostText());
            editor.putInt(ElmConnection.SETTING_PORT, ElmConnection.port(portText()));
        }
        return true;
    }


    //****************************************************************************************
    // Test
    //****************************************************************************************

    private void startTest() {
        //of an earlier test
        result.setVisibility(View.GONE);
        ElmTransport transport;
        String name;
        if (isWlan()) {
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
        testing = transport;
        testButton.setEnabled(false);
        show(GREY, activity.getString(R.string.connection_testing));
        runWhenFree(transport, name, isWlan(), ++test, 100);
    }

    //the task of the main page may still be closing its connection, an adapter only takes one
    private void runWhenFree(ElmTransport transport, String name, boolean wlan, int number, int tries) {
        if (number != test) return;
        if (ElmService.isRunning() && tries > 0) {
            MAIN.postDelayed(() -> runWhenFree(transport, name, wlan, number, tries - 1), 100);
            return;
        }
        final Context context = activity.getApplicationContext();
        new Thread(() -> {
            int colour = RED;
            String text;
            try {
                ElmCheck check = ElmCheck.run(transport);
                if (check.version == null) text = context.getString(R.string.connection_no_elm, name);
                else if (!check.isSupported()) text = context.getString(R.string.connection_old_elm, name, check.version);
                else {
                    colour = GREEN;
                    text = context.getString(R.string.connection_ok, name, check.version)
                            + (check.voltage == null ? "" : ", " + check.voltage + " V");
                }
            }
            catch (IOException | RuntimeException e) {
                Log.w(TAG, "Test failed", e);
                text = context.getString(wlan ? R.string.connection_failed_wlan : R.string.connection_failed_bluetooth);
            }
            final int finalColour = colour;
            final String finalText = text;
            MAIN.post(() -> {
                if (number != test) return;
                testing = null;
                testButton.setEnabled(true);
                show(finalColour, finalText);
            });
        }, "ELM327 test").start();
    }

    //also when the settings are left, so that the adapter is free for the main page
    void stopTest() {
        test++;
        final ElmTransport transport = testing;
        testing = null;
        testButton.setEnabled(true);
        result.setVisibility(View.GONE);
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

    private void show(int colour, String text) {
        result.setText(text);
        result.setTextColor(colour);
        result.setVisibility(View.VISIBLE);
    }
}
