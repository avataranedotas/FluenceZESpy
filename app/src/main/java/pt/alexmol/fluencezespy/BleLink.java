package pt.alexmol.fluencezespy;

import java.io.IOException;

/** A Bluetooth LE connection that carries packets of bytes. Used for a single connection only. */
interface BleLink {

    /** Called by any thread. */
    interface Listener {

        void onReceived(byte[] packet);

        void onLost();
    }

    //blocks until packets can be sent and received, or throws. Another thread can abort it with close().
    void open(Listener listener) throws IOException;

    //bytes that fit into one packet
    int maxPacket();

    //blocks until the next packet can be sent
    void send(byte[] packet) throws IOException;

    //may be called at any time and from any thread
    void close();
}
