package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The Bluetooth LE devices that a search has found, those that are probably an ELM327 first. The others
 * keep the order in which they were found, so that they do not move while the user taps one.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class BleDeviceList {

    static class Device {

        final String address;
        String name;            //null if it sends none
        int rssi;               //in dBm
        boolean paired;
        boolean likely;
        boolean serial;         //has a service that could carry the text of an ELM327

        private Device(String address) {
            this.address = address;
        }

        //1 to 4
        int bars() {
            return rssi >= -60 ? 4 : rssi >= -70 ? 3 : rssi >= -80 ? 2 : 1;
        }
    }

    //parts of the names of common adapters, in lower case
    private static final String[] NAMES = {"obd", "elm327", "vlink", "v-link", "wic_", "wican", "veepeak",
            "konnwei", "kw90", "carista", "unicarscan", "ios-", "bm-ios", "fd-ios"};

    //Only known from OBD adapters. The others are general ones for serial data, that for example battery
    //monitors and fitness trackers have as well.
    private static final UUID[] SERVICES = {BleProfile.uuid("18f0"),
            BleProfile.uuid("e7810a71-73ae-499d-8c15-faa9aef0c3f2")};

    private final Map<String, Device> devices = new LinkedHashMap<>();

    void clear() {
        devices.clear();
    }

    //name: null if unknown, services: those that the device announces
    void add(String address, String name, int rssi, boolean paired, List<UUID> services) {
        Device device = devices.get(address);
        if (device == null) {
            device = new Device(address);
            devices.put(address, device);
        }
        //may only be in some of the packets
        if (name != null && !name.trim().isEmpty()) device.name = name.trim();
        device.rssi = rssi;
        device.paired = paired;
        if (isLikely(device.name, services)) device.likely = true;
        for (UUID service : services) if (BleProfile.isKnownService(service)) device.serial = true;
    }

    private static boolean isLikely(String name, List<UUID> services) {
        for (UUID service : services) {
            for (UUID known : SERVICES) if (known.equals(service)) return true;
        }
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        for (String part : NAMES) if (lower.contains(part)) return true;
        return false;
    }

    List<Device> likely() {
        List<Device> list = new ArrayList<>();
        for (Device device : devices.values()) if (device.likely) list.add(device);
        return list;
    }

    //one without a name only if it could be an adapter
    List<Device> others() {
        List<Device> list = new ArrayList<>();
        for (Device device : devices.values()) {
            if (!device.likely && (device.name != null || device.serial)) list.add(device);
        }
        return list;
    }

    //not in one of the lists
    int withoutName() {
        return devices.size() - likely().size() - others().size();
    }

    //the name alone does not tell which one it is
    boolean needsAddress(Device device) {
        if (device.name == null) return true;
        for (Device other : devices.values()) {
            if (other != device && device.name.equals(other.name)) return true;
        }
        return false;
    }
}
