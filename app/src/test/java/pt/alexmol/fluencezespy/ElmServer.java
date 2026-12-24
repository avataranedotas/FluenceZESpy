package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Offers a simulated ELM327 on a local TCP port, as an adapter with WLAN does. */
abstract class ElmServer {

    private final ServerSocket server;
    private volatile Socket client;
    //the adapter still takes commands, but the answers get lost
    volatile boolean silent = false;
    volatile int connections = 0;
    //the first lines arrive late and one by one, as they sometimes do over WLAN
    volatile int lateLines = 0;
    volatile int lateMillis = 0;

    //port: 0 = any free one
    ElmServer(int port) throws IOException {
        server = new ServerSocket(port, 5, InetAddress.getByName("127.0.0.1"));
        start(() -> {
            while (true) {
                Socket socket = server.accept();
                socket.setTcpNoDelay(true);
                client = socket;
                connections++;
                serve(socket);
            }
        });
    }

    //one for each connection
    abstract ElmTransport createElm() throws IOException;

    int port() {
        return server.getLocalPort();
    }

    private void serve(Socket socket) throws IOException {
        ElmTransport elm = createElm();
        elm.connect();
        InputStream fromApp = socket.getInputStream();
        OutputStream toElm = elm.getOutputStream();
        start(() -> {
            try {
                int data;
                while ((data = fromApp.read()) != -1) toElm.write(data);
            }
            finally {
                elm.close();
                socket.close();
            }
        });
        start(() -> {
            InputStream fromElm = elm.getInputStream();
            byte[] buffer = new byte[1024];
            while (true) {
                int count = 0;
                while (count < buffer.length && fromElm.available() > 0) {
                    buffer[count++] = (byte) fromElm.read();
                    if (lateLines > 0 && buffer[count - 1] == '\r') {
                        lateLines--;
                        Thread.sleep(lateMillis);
                        break;
                    }
                }
                if (count > 0 && !silent) socket.getOutputStream().write(buffer, 0, count);
                if (count == 0) Thread.sleep(1);
            }
        });
    }

    //ends the current connection, the server goes on
    void drop() throws IOException {
        if (client != null) client.close();
    }

    void close() throws IOException {
        server.close();
        drop();
    }

    private interface Work {
        void run() throws IOException, InterruptedException;
    }

    private static void start(Work work) {
        Thread thread = new Thread(() -> {
            try {
                work.run();
            }
            catch (IOException | InterruptedException e) {
                //the connection or the server was closed
            }
        });
        thread.setDaemon(true);
        thread.start();
    }
}
