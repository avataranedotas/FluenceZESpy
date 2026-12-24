package pt.alexmol.fluencezespy;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/**
 * The connection to a real ELM327, over the serial port profile of a paired Bluetooth device.
 */
class BluetoothElmTransport implements ElmTransport {

    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final BluetoothSocket socket;

    BluetoothElmTransport(BluetoothDevice device) throws IOException {
        socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
    }

    @Override
    public void connect() throws IOException {
        socket.connect();
    }

    @Override
    public boolean isConnected() {
        return socket.isConnected();
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return socket.getInputStream();
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        return socket.getOutputStream();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
