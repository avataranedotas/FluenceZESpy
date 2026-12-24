package pt.alexmol.fluencezespy;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * The connection to an ELM327 over WLAN, a plain TCP connection.
 *
 * Other than with Bluetooth the system does not tell when the adapter is gone, so this class finds out:
 * the adapter closes the connection, or it does not answer a command for some seconds. Then
 * isConnected() returns false.
 */
class WlanElmTransport implements ElmTransport {

    private static final int CONNECT_TIMEOUT = 5000;
    private static final int SILENCE_TIMEOUT = 10000;

    private final Network network;
    private final String host;
    private final int port;
    private final int silenceMillis;
    private final Socket socket = new Socket();

    private volatile boolean connected = false;

    //guarded by received
    private final StringBuilder received = new StringBuilder();
    private long waitingSince = 0;      //nanoTime() of the first command without any answer, or 0

    //network: null = the system chooses
    WlanElmTransport(Network network, String host, int port) {
        this(network, host, port, SILENCE_TIMEOUT);
    }

    WlanElmTransport(Network network, String host, int port, int silenceMillis) {
        this.network = network;
        this.host = host;
        this.port = port;
        this.silenceMillis = silenceMillis;
    }

    //The WLAN of an adapter has no internet access, the system may then prefer the mobile network.
    //Null if this device is not in a WLAN, for example because it is the hotspot itself.
    @SuppressWarnings("deprecation")
    static Network findWlan(Context context) {
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        for (Network network : manager.getAllNetworks()) {
            NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
            if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return network;
        }
        return null;
    }

    @Override
    public void connect() throws IOException {
        try {
            open();
        }
        catch (IOException e) {
            throw new IOException(withoutAddress(e.toString()), e);
        }
    }

    //the message goes to the traffic log, which the user may give to others
    private String withoutAddress(String message) {
        return message.replace(host, "x").replaceAll("\\d{1,3}(\\.\\d{1,3}){3}", "x");
    }

    private void open() throws IOException {
        InetAddress address = network == null ? InetAddress.getByName(host) : network.getByName(host);
        if (network != null) network.bindSocket(socket);
        socket.setTcpNoDelay(true);
        socket.connect(new InetSocketAddress(address, port), CONNECT_TIMEOUT);
        connected = true;

        final InputStream in = socket.getInputStream();
        Thread reader = new Thread("ELM327 WLAN") {
            @Override
            public void run() {
                receive(in);
            }
        };
        reader.setDaemon(true);
        reader.start();
    }

    //until the connection ends
    private void receive(InputStream in) {
        byte[] buffer = new byte[1024];
        try {
            int count;
            while ((count = in.read(buffer)) != -1) {
                synchronized (received) {
                    for (int i = 0; i < count; i++) received.append((char) (buffer[i] & 0xFF));
                    waitingSince = 0;
                }
            }
        }
        catch (IOException e) {
            //closed or lost
        }
        close();
    }

    @Override
    public boolean isConnected() {
        synchronized (received) {
            if (connected && waitingSince != 0
                    && System.nanoTime() - waitingSince > silenceMillis * 1000000L) close();
        }
        return connected;
    }

    @Override
    public InputStream getInputStream() {
        return new InputStream() {
            @Override
            public int available() {
                synchronized (received) {
                    return received.length();
                }
            }

            //the app only reads what is available, so this never has to block
            @Override
            public int read() {
                synchronized (received) {
                    if (received.length() == 0) return -1;
                    char data = received.charAt(0);
                    received.deleteCharAt(0);
                    return data;
                }
            }
        };
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        final OutputStream out = socket.getOutputStream();
        return new OutputStream() {
            @Override
            public void write(int data) throws IOException {
                write(new byte[]{(byte) data}, 0, 1);
            }

            @Override
            public void write(byte[] data, int offset, int length) throws IOException {
                //only a complete command must have an answer, 0x00 may have none
                if (length > 0 && data[offset + length - 1] == '\r') {
                    synchronized (received) {
                        if (waitingSince == 0) waitingSince = System.nanoTime();
                    }
                }
                try {
                    out.write(data, offset, length);
                }
                catch (IOException e) {
                    WlanElmTransport.this.close();
                    throw e;
                }
            }
        };
    }

    @Override
    public void close() {
        connected = false;
        try {
            socket.close();
        }
        catch (IOException e) {
            //nothing left to do
        }
    }
}
