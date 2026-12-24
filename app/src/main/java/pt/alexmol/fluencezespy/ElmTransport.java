package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * One connection to an ELM327. An instance is used for a single connection only, like a
 * BluetoothSocket: after close() it can not be connected again.
 */
interface ElmTransport {

    //Opens the connection. Blocks until it is open or throws. Another thread can abort it with close().
    void connect() throws IOException;

    boolean isConnected();

    //available() must return without blocking, the caller polls it before each read()
    InputStream getInputStream() throws IOException;

    OutputStream getOutputStream() throws IOException;

    //may be called at any time and from any thread
    void close() throws IOException;
}
