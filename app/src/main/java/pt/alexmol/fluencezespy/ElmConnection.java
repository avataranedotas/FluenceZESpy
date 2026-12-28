package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The kind of connection to the ELM327 and the address of a WLAN or Bluetooth LE adapter, as chosen in
 * the settings. The address of an adapter with classic Bluetooth is in "deviceAddress".
 */
class ElmConnection {

    static final String SETTING_WLAN = "wlanconnection";
    static final String SETTING_BLE = "bleconnection";
    static final String SETTING_BLE_ADDRESS = "bleaddress";
    static final String SETTING_BLE_NAME = "blename";
    static final String SETTING_HOST = "wlanhost";
    static final String SETTING_PORT = "wlanport";

    //what most adapters use as access point
    static final String DEFAULT_HOST = "192.168.0.10";
    static final int DEFAULT_PORT = 35000;

    final boolean wlan;
    final String host;
    final int port;
    final boolean ble;
    final String bleAddress;    //null = none chosen yet
    final String bleName;       //null = unknown

    private ElmConnection(boolean wlan, String host, int port, boolean ble, String bleAddress,
                          String bleName) {
        this.wlan = wlan;
        this.host = host;
        this.port = port;
        this.ble = ble;
        this.bleAddress = bleAddress;
        this.bleName = bleName;
    }

    static ElmConnection load(Context context) {
        SharedPreferences settings = context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        boolean wlan = settings.getBoolean(SETTING_WLAN, false);
        return new ElmConnection(wlan, settings.getString(SETTING_HOST, DEFAULT_HOST),
                settings.getInt(SETTING_PORT, DEFAULT_PORT), !wlan && settings.getBoolean(SETTING_BLE, false),
                settings.getString(SETTING_BLE_ADDRESS, null), settings.getString(SETTING_BLE_NAME, null));
    }

    static boolean isWlan(Context context) {
        return load(context).wlan;
    }

    //an IPv4 address or a name, without protocol, port and path. Names of adapters may contain "_".
    static boolean isHost(String text) {
        if (text.matches("[0-9.]+")) {
            String part = "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)";
            return text.matches(part + "(\\." + part + "){3}");
        }
        return text.length() <= 253 && text.matches("[A-Za-z0-9_]([A-Za-z0-9_-]*[A-Za-z0-9_])?"
                + "(\\.[A-Za-z0-9_]([A-Za-z0-9_-]*[A-Za-z0-9_])?)*");
    }

    //-1 if this is not a port
    static int port(String text) {
        if (!text.matches("\\d{1,5}")) return -1;
        int port = Integer.parseInt(text);
        return port >= 1 && port <= 65535 ? port : -1;
    }
}
