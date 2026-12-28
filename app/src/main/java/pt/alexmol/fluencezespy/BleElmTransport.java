package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * The connection to an ELM327 over Bluetooth LE. The packets are only pieces of a stream: a command or an
 * answer may need several of them.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class BleElmTransport implements ElmTransport {

    //an adapter that is still connected may no longer answer
    private static final int SILENCE_TIMEOUT = 10000;

    private final BleLink link;
    private final int silenceMillis;

    private volatile boolean connected = false;
    private volatile boolean closed = false;

    //guarded by received
    private final StringBuilder received = new StringBuilder();
    private long waitingSince = 0;      //nanoTime() of the first command without any answer, or 0

    BleElmTransport(BleLink link) {
        this(link, SILENCE_TIMEOUT);
    }

    BleElmTransport(BleLink link, int silenceMillis) {
        this.link = link;
        this.silenceMillis = silenceMillis;
    }

    @Override
    public void connect() throws IOException {
        if (closed) throw new IOException("Closed");
        link.open(new BleLink.Listener() {
            @Override
            public void onReceived(byte[] packet) {
                synchronized (received) {
                    for (byte data : packet) received.append((char) (data & 0xFF));
                    waitingSince = 0;
                }
            }

            @Override
            public void onLost() {
                close();
            }
        });
        connected = true;
        //lost or closed in the meantime
        if (closed) {
            close();
            throw new IOException("Closed");
        }
    }

    @Override
    public boolean isConnected() {
        boolean silent;
        synchronized (received) {
            silent = waitingSince != 0 && System.nanoTime() - waitingSince > silenceMillis * 1000000L;
        }
        if (connected && silent) close();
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
    public OutputStream getOutputStream() {
        return new OutputStream() {
            @Override
            public void write(int data) throws IOException {
                write(new byte[]{(byte) data}, 0, 1);
            }

            @Override
            public void write(byte[] data, int offset, int length) throws IOException {
                if (!connected) throw new IOException("Not connected");
                //only a complete command must have an answer, 0x00 may have none
                if (length > 0 && data[offset + length - 1] == '\r') {
                    synchronized (received) {
                        if (waitingSince == 0) waitingSince = System.nanoTime();
                    }
                }
                try {
                    int end = offset + length;
                    for (int start = offset; start < end; ) {
                        int next = Math.min(end, start + link.maxPacket());
                        link.send(Arrays.copyOfRange(data, start, next));
                        start = next;
                    }
                }
                catch (IOException e) {
                    BleElmTransport.this.close();
                    throw e;
                }
            }
        };
    }

    @Override
    public void close() {
        closed = true;
        connected = false;
        link.close();
    }
}
