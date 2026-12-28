package pt.alexmol.fluencezespy;

import java.util.List;
import java.util.UUID;

/**
 * Finds the two characteristics of a Bluetooth LE adapter that carry the text of the ELM327. There is no
 * standard for it as with classic Bluetooth, each family of adapters has its own service.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class BleProfile {

    /** What the adapter offers. */
    static class Characteristic {

        final UUID service;
        final UUID id;
        final boolean notify;
        final boolean indicate;
        final boolean write;
        final boolean writeWithoutResponse;

        Characteristic(UUID service, UUID id, boolean notify, boolean indicate, boolean write,
                       boolean writeWithoutResponse) {
            this.service = service;
            this.id = id;
            this.notify = notify;
            this.indicate = indicate;
            this.write = write;
            this.writeWithoutResponse = writeWithoutResponse;
        }

        boolean canSend() {
            return notify || indicate;
        }

        boolean canReceive() {
            return write || writeWithoutResponse;
        }
    }

    private static final String BASE = "-0000-1000-8000-00805f9b34fb";

    //service, characteristic from the adapter, characteristic to the adapter
    private static final String[][] KNOWN = {
            {"fff0", "fff1", "fff2"},
            {"ffe0", "ffe1", "ffe1"},
            {"18f0", "2af0", "2af1"},
            {"fee0", "fee1", "fee1"},
            {"e7810a71-73ae-499d-8c15-faa9aef0c3f2", "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f",
                    "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"},
            {"49535343-fe7d-4ae5-8fa9-9fafd205e455", "49535343-1e4d-4bd9-ba61-23c647249616",
                    "49535343-8841-43f4-a8d4-ecbe34729bb3"},
            {"6e400001-b5a3-f393-e0a9-e50e24dcca9e", "6e400003-b5a3-f393-e0a9-e50e24dcca9e",
                    "6e400002-b5a3-f393-e0a9-e50e24dcca9e"},
    };

    //of every device: access, attributes, device information, battery
    private static final String[] STANDARD = {"1800", "1801", "180a", "180f"};

    final Characteristic fromAdapter;
    final Characteristic toAdapter;

    private BleProfile(Characteristic fromAdapter, Characteristic toAdapter) {
        this.fromAdapter = fromAdapter;
        this.toAdapter = toAdapter;
    }

    static UUID uuid(String text) {
        return UUID.fromString(text.length() == 4 ? "0000" + text + BASE : text);
    }

    static boolean isKnownService(UUID service) {
        for (String[] known : KNOWN) if (uuid(known[0]).equals(service)) return true;
        return false;
    }

    //null if nothing fits
    static BleProfile choose(List<Characteristic> offered) {
        for (String[] known : KNOWN) {
            UUID service = uuid(known[0]);
            Characteristic first = find(offered, service, uuid(known[1]));
            Characteristic second = find(offered, service, uuid(known[2]));
            if (first != null && second != null) {
                if (first.canSend() && second.canReceive()) return new BleProfile(first, second);
                //some adapters have them the other way round
                if (second.canSend() && first.canReceive()) return new BleProfile(second, first);
            }
            BleProfile other = inService(offered, service);
            if (other != null) return other;
        }
        for (Characteristic characteristic : offered) {
            if (isStandard(characteristic.service)) continue;
            BleProfile other = inService(offered, characteristic.service);
            if (other != null) return other;
        }
        return null;
    }

    private static BleProfile inService(List<Characteristic> offered, UUID service) {
        Characteristic from = null;
        Characteristic to = null;
        for (Characteristic characteristic : offered) {
            if (!characteristic.service.equals(service)) continue;
            if (from == null && characteristic.canSend()) from = characteristic;
            //rather one that only receives
            if (characteristic.canReceive() && (to == null || to.canSend() && !characteristic.canSend())) {
                to = characteristic;
            }
        }
        return from == null || to == null ? null : new BleProfile(from, to);
    }

    private static Characteristic find(List<Characteristic> offered, UUID service, UUID id) {
        for (Characteristic characteristic : offered) {
            if (characteristic.service.equals(service) && characteristic.id.equals(id)) return characteristic;
        }
        return null;
    }

    private static boolean isStandard(UUID service) {
        for (String standard : STANDARD) if (uuid(standard).equals(service)) return true;
        return false;
    }
}
