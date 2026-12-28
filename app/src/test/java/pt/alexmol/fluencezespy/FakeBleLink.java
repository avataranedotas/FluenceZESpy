package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** A Bluetooth LE adapter: a simulated ELM327 behind packets of limited length that arrive late. */
class FakeBleLink implements BleLink {

    private final ElmTransport elm;
    private final int packet;
    private final int intervalMillis;
    private volatile Listener listener;
    private volatile boolean open = false;
    //the adapter still takes commands, but the answers get lost
    volatile boolean silent = false;
    volatile int longestSent = 0;
    volatile int longestReceived = 0;

    FakeBleLink(ElmTransport elm, int packet, int intervalMillis) {
        this.elm = elm;
        this.packet = packet;
        this.intervalMillis = intervalMillis;
    }

    @Override
    public void open(Listener listener) throws IOException {
        this.listener = listener;
        elm.connect();
        open = true;
        final InputStream in = elm.getInputStream();
        Thread thread = new Thread(() -> {
            try {
                while (open) {
                    Thread.sleep(intervalMillis);
                    byte[] data = new byte[packet];
                    int count = 0;
                    while (count < packet && in.available() > 0) data[count++] = (byte) in.read();
                    if (count == 0 || silent) continue;
                    longestReceived = Math.max(longestReceived, count);
                    listener.onReceived(java.util.Arrays.copyOf(data, count));
                }
            }
            catch (IOException | InterruptedException e) {
                //closed
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public int maxPacket() {
        return packet;
    }

    @Override
    public void send(byte[] data) throws IOException {
        if (!open) throw new IOException("Not connected");
        longestSent = Math.max(longestSent, data.length);
        OutputStream out = elm.getOutputStream();
        for (byte b : data) out.write(b);
    }

    //the adapter is gone
    void lose() {
        open = false;
        listener.onLost();
    }

    @Override
    public void close() {
        open = false;
        try {
            elm.close();
        }
        catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
