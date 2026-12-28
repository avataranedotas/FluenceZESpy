package pt.alexmol.fluencezespy;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.content.Context;
import android.os.Build;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Bluetooth LE connection of Android to an adapter.
 *
 * Android only takes one operation at a time and reports its end to a callback, so each step here waits
 * for the callback of the one before. The messages of the exceptions go to the traffic log, so they
 * contain neither the address nor the name of the adapter.
 */
@SuppressLint("MissingPermission")  //a missing one ends as IOException
class GattBleLink implements BleLink {

    private static final UUID CLIENT_CONFIGURATION = BleProfile.uuid("2902");
    private static final int WANTED_MTU = 517;
    private static final int DEFAULT_PACKET = 20;
    //some adapters refuse longer packets whatever the MTU is, and no command is that long
    private static final int LONGEST_PACKET = 180;

    private static final long CONNECT_TIMEOUT = 10000;
    private static final long STEP_TIMEOUT = 5000;
    private static final long MTU_TIMEOUT = 2000;
    private static final long SCAN_TIMEOUT = 5000;
    //the user has to type the number of the adapter
    private static final long PAIRING_TIMEOUT = 60000;

    //the status codes of a missing or outdated pairing: authentication, authorization, encryption key
    //size, encryption, and the general one of Android
    private static final int[] NOT_PAIRED = {0x05, 0x08, 0x0C, 0x0F, 0x89};
    //The same if the connection ends. There 0x08 means that the adapter is out of reach.
    private static final int[] LOST_NOT_PAIRED = {0x05, 0x89};

    private final Context context;
    private final BluetoothAdapter adapter;
    private final String address;
    private final boolean mayPair;

    /** What is waited for. A late answer to an earlier step must not end the current one. */
    private enum Step {CONNECT, MTU, SERVICES, NOTIFICATIONS, WRITE}

    //all below guarded by this
    private Step step = Step.CONNECT;
    private BluetoothGatt gatt;
    private boolean closed = false;
    private boolean linkUp = false;
    private int lostStatus = 0;
    private boolean ready = false;
    private boolean stepDone = false;
    private int stepStatus = 0;
    private int packet = DEFAULT_PACKET;
    private BluetoothGattCharacteristic toAdapter;
    private int writeType;
    private Listener listener;

    //mayPair: whether to wait for the user while the system asks for the number of the adapter
    GattBleLink(Context context, BluetoothAdapter adapter, String address, boolean mayPair) {
        this.context = context;
        this.adapter = adapter;
        this.address = address;
        this.mayPair = mayPair;
    }

    @Override
    public void open(Listener listener) throws IOException {
        synchronized (this) {
            this.listener = listener;
        }
        try {
            try {
                connect(adapter.getRemoteDevice(address));
            }
            catch (BlePairingException e) {
                throw e;
            }
            catch (IOException e) {
                //The first attempt often fails for no reason. Android also needs a search to know the kind
                //of the address, unless the device is paired or the address is a public one.
                release();
                checkOpen();
                BluetoothDevice found = BleScan.find(context, adapter, address, SCAN_TIMEOUT);
                checkOpen();
                if (found == null && BleScan.isAllowed(context)) throw e;
                connect(found != null ? found : adapter.getRemoteDevice(address));
            }
        }
        catch (SecurityException | IllegalArgumentException e) {
            throw new IOException("Bluetooth LE is not possible: " + e.getClass().getSimpleName());
        }
    }

    private void connect(BluetoothDevice device) throws IOException {
        boolean paired = device.getBondState() == BluetoothDevice.BOND_BONDED;
        synchronized (this) {
            checkOpen();
            begin(Step.CONNECT);
            packet = DEFAULT_PACKET;
            gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE);
            if (gatt == null) throw new IOException("Bluetooth LE is not available");
        }
        check("connect", await(CONNECT_TIMEOUT));
        try {
            setUp(device);
        }
        catch (BlePairingException e) {
            throw e;
        }
        catch (IOException e) {
            //an adapter that refuses the pairing ends the connection
            if (!paired && device.getBondState() != BluetoothDevice.BOND_NONE) waitForPairing(device);
            throw e;
        }
    }

    private void setUp(BluetoothDevice device) throws IOException {
        BluetoothGatt gatt = current();
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);

        //cheap adapters may not answer, then it stays at 20 bytes
        begin(Step.MTU);
        if (gatt.requestMtu(WANTED_MTU)) await(MTU_TIMEOUT);

        begin(Step.SERVICES);
        if (!gatt.discoverServices()) throw new IOException("No search for services");
        check("services", await(CONNECT_TIMEOUT));

        //An adapter may offer the same service twice, so what was chosen is found by its position
        List<BluetoothGattCharacteristic> characteristics = new ArrayList<>();
        for (BluetoothGattService service : gatt.getServices()) characteristics.addAll(service.getCharacteristics());
        List<BleProfile.Characteristic> offered = offered(characteristics);
        BleProfile profile = BleProfile.choose(offered);
        if (profile == null) throw new IOException("Not a known kind of adapter");
        BluetoothGattCharacteristic from = characteristics.get(offered.indexOf(profile.fromAdapter));
        BluetoothGattCharacteristic to = characteristics.get(offered.indexOf(profile.toAdapter));
        synchronized (this) {
            toAdapter = to;
            writeType = profile.toAdapter.writeWithoutResponse ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
        }

        if (!gatt.setCharacteristicNotification(from, true)) throw new IOException("No notifications");
        int status = subscribe(gatt, from, profile.fromAdapter.notify);
        if (device.getBondState() == BluetoothDevice.BOND_BONDING || isNotPaired(status)) {
            pair(device);
            status = subscribe(gatt, from, profile.fromAdapter.notify);
            if (isNotPaired(status)) throw new BlePairingException("The adapter does not accept the pairing");
        }
        check("notifications", status);

        synchronized (this) {
            checkLink();
            ready = true;
        }
    }

    //returns the status
    private int subscribe(BluetoothGatt gatt, BluetoothGattCharacteristic from, boolean notify) throws IOException {
        BluetoothGattDescriptor descriptor = from.getDescriptor(CLIENT_CONFIGURATION);
        //a few adapters send without being asked
        if (descriptor == null) return BluetoothGatt.GATT_SUCCESS;
        byte[] value = notify ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
        //busy for a moment after the pairing
        for (int i = 0; ; i++) {
            begin(Step.NOTIFICATIONS);
            if (write(gatt, descriptor, value)) break;
            if (i == 20) throw new IOException("No notifications");
            pause(100);
        }
        return await(STEP_TIMEOUT);
    }

    private void pair(BluetoothDevice device) throws IOException {
        if (!mayPair) throw new BlePairingException("The adapter is not paired");
        //refused in spite of the pairing: the adapter has forgotten it
        if (device.getBondState() == BluetoothDevice.BOND_BONDED) {
            throw new BlePairingException("The adapter does not know the pairing any more");
        }
        if (device.getBondState() == BluetoothDevice.BOND_NONE && !device.createBond()) {
            throw new BlePairingException("The pairing did not start");
        }
        waitForPairing(device);
    }

    private void waitForPairing(BluetoothDevice device) throws IOException {
        if (!mayPair) throw new BlePairingException("The adapter is not paired");
        long start = System.nanoTime();
        boolean started = false;
        while (true) {
            checkOpen();
            int state = device.getBondState();
            if (state == BluetoothDevice.BOND_BONDED) return;
            if (state == BluetoothDevice.BOND_BONDING) started = true;
            long millis = (System.nanoTime() - start) / 1000000L;
            if (millis > PAIRING_TIMEOUT || state == BluetoothDevice.BOND_NONE && (started || millis > 2000)) {
                throw new BlePairingException("The adapter was not paired");
            }
            pause(100);
        }
    }

    private static boolean isNotPaired(int status) {
        return contains(NOT_PAIRED, status);
    }

    private static boolean contains(int[] codes, int status) {
        for (int code : codes) if (status == code) return true;
        return false;
    }

    //in the same order
    private static List<BleProfile.Characteristic> offered(List<BluetoothGattCharacteristic> characteristics) {
        List<BleProfile.Characteristic> offered = new ArrayList<>();
        for (BluetoothGattCharacteristic characteristic : characteristics) {
            int properties = characteristic.getProperties();
            offered.add(new BleProfile.Characteristic(characteristic.getService().getUuid(), characteristic.getUuid(),
                    (properties & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0,
                    (properties & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0,
                    (properties & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0,
                    (properties & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0));
        }
        return offered;
    }


    //****************************************************************************************
    // Data
    //****************************************************************************************

    @Override
    public synchronized int maxPacket() {
        return packet;
    }

    @Override
    public void send(byte[] data) throws IOException {
        BluetoothGatt gatt;
        BluetoothGattCharacteristic to;
        int type;
        synchronized (this) {
            if (!ready || !linkUp) throw new IOException("Not connected");
            gatt = this.gatt;
            to = toAdapter;
            type = writeType;
        }
        //may still be busy for a moment
        for (int i = 0; ; i++) {
            begin(Step.WRITE);
            if (write(gatt, to, data, type)) break;
            if (i == 20) throw new IOException("Not sent");
            pause(10);
        }
        check("write", await(STEP_TIMEOUT));
    }

    @SuppressWarnings("deprecation")
    private static boolean write(BluetoothGatt gatt, BluetoothGattCharacteristic to, byte[] data, int type) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return gatt.writeCharacteristic(to, data, type) == BluetoothStatusCodes.SUCCESS;
        }
        //Android itself takes them from here if it has to repeat the write
        to.setWriteType(type);
        to.setValue(data);
        return gatt.writeCharacteristic(new Outgoing(to, type, data));
    }

    /**
     * What is sent, up to Android 12. There a characteristic also holds what was received last, and many adapters
     * use the same one for both directions. A packet that arrives at the wrong moment would replace the command and
     * go back to the adapter, past the check for read requests. So Android gets the command from an object of its own.
     */
    @SuppressWarnings("deprecation")
    private static final class Outgoing extends BluetoothGattCharacteristic {

        private final BluetoothGattCharacteristic target;
        private final int type;
        private final byte[] data;

        Outgoing(BluetoothGattCharacteristic target, int type, byte[] data) {
            super(target.getUuid(), target.getProperties(), target.getPermissions());
            this.target = target;
            this.type = type;
            this.data = data;
        }

        @Override
        public BluetoothGattService getService() {
            return target.getService();
        }

        @Override
        public int getInstanceId() {
            return target.getInstanceId();
        }

        @Override
        public int getWriteType() {
            return type;
        }

        @Override
        public byte[] getValue() {
            return data;
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean write(BluetoothGatt gatt, BluetoothGattDescriptor descriptor, byte[] data) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return gatt.writeDescriptor(descriptor, data) == BluetoothStatusCodes.SUCCESS;
        }
        return descriptor.setValue(data) && gatt.writeDescriptor(descriptor);
    }


    //****************************************************************************************
    // Steps
    //****************************************************************************************

    private synchronized void begin(Step next) throws IOException {
        if (next != Step.CONNECT) checkLink();
        step = next;
        stepDone = false;
    }

    private synchronized void checkLink() throws IOException {
        checkOpen();
        if (!linkUp) throw new IOException("Bluetooth LE connection lost: status " + lostStatus);
    }

    private synchronized void end(BluetoothGatt gatt, Step ended, int status) {
        if (gatt != this.gatt || ended != step) return;
        stepDone = true;
        stepStatus = status;
        notifyAll();
    }

    //Returns the status of the step, or -1 if nothing came in time. Without the connection no step ends any more.
    private synchronized int await(long millis) throws IOException {
        long end = System.nanoTime() + millis * 1000000L;
        while (!stepDone) {
            checkOpen();
            if (step != Step.CONNECT && !linkUp) {
                if (contains(LOST_NOT_PAIRED, lostStatus)) return lostStatus;
                checkLink();
            }
            long left = (end - System.nanoTime()) / 1000000L;
            if (left <= 0) return -1;
            pauseLocked(left);
        }
        checkOpen();
        return stepStatus;
    }

    private static void check(String step, int status) throws IOException {
        if (status == BluetoothGatt.GATT_SUCCESS) return;
        throw new IOException("Bluetooth LE " + step + (status == -1 ? ": no answer" : ": status " + status));
    }

    private synchronized void checkOpen() throws IOException {
        if (closed) throw new IOException("Closed");
    }

    private synchronized BluetoothGatt current() throws IOException {
        checkOpen();
        return gatt;
    }

    private synchronized void pause(long millis) throws IOException {
        checkOpen();
        pauseLocked(millis);
    }

    private void pauseLocked(long millis) throws IOException {
        try {
            wait(millis);
        }
        catch (InterruptedException e) {
            throw new IOException("Interrupted");
        }
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {

        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            boolean lost;
            Listener receiver;
            synchronized (GattBleLink.this) {
                if (gatt != GattBleLink.this.gatt) return;
                linkUp = newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS;
                lost = ready && !linkUp;
                receiver = listener;
                if (!linkUp) lostStatus = status == BluetoothGatt.GATT_SUCCESS ? BluetoothGatt.GATT_FAILURE : status;
                end(gatt, Step.CONNECT, linkUp ? BluetoothGatt.GATT_SUCCESS : lostStatus);
                //a step that is still waiting ends as well
                GattBleLink.this.notifyAll();
            }
            if (lost) receiver.onLost();
        }

        @Override
        public void onMtuChanged(BluetoothGatt gatt, int mtu, int status) {
            synchronized (GattBleLink.this) {
                if (gatt == GattBleLink.this.gatt && status == BluetoothGatt.GATT_SUCCESS) {
                    packet = Math.max(DEFAULT_PACKET, Math.min(LONGEST_PACKET, mtu - 3));
                }
            }
            end(gatt, Step.MTU, status);
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            end(gatt, Step.SERVICES, status);
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor descriptor, int status) {
            end(gatt, Step.NOTIFICATIONS, status);
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, int status) {
            end(gatt, Step.WRITE, status);
        }

        //up to Android 12
        @Override
        @SuppressWarnings("deprecation")
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            onCharacteristicChanged(gatt, characteristic, characteristic.getValue());
        }

        //since Android 13
        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, byte[] value) {
            Listener receiver;
            synchronized (GattBleLink.this) {
                if (gatt != GattBleLink.this.gatt) return;
                receiver = listener;
            }
            if (value != null) receiver.onReceived(value);
        }
    };

    //ends the current attempt
    private void release() {
        BluetoothGatt old;
        synchronized (this) {
            old = gatt;
            gatt = null;
            linkUp = false;
            ready = false;
            notifyAll();
        }
        if (old == null) return;
        try {
            old.disconnect();
            old.close();
        }
        catch (SecurityException e) {
            //the permission was taken away, the system closes it
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            closed = true;
        }
        release();
    }
}
