package pt.alexmol.fluencezespy;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** WlanElmTransport and ElmCheck with a small ELM327 on a local TCP port. */
public class WlanElmTransportTest {

    private ServerSocket server;
    private volatile Socket client;
    private volatile String version = "ELM327 v2.3";
    private volatile boolean silent = false;

    @Before
    public void startServer() throws IOException {
        server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(() -> {
            try {
                while (true) serve(server.accept());
            }
            catch (IOException e) {
                //end of the test
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private void serve(Socket socket) {
        client = socket;
        try {
            StringBuilder command = new StringBuilder();
            int data;
            while ((data = socket.getInputStream().read()) != -1) {
                if (data == 0) continue;
                if (data != '\r') {
                    command.append((char) data);
                    continue;
                }
                String answer = command.toString().equals("ati") ? version
                        : command.toString().equals("atrv") ? "13.2V" : "?";
                command.setLength(0);
                if (!silent) socket.getOutputStream().write((answer + "\r\r>").getBytes());
            }
        }
        catch (IOException e) {
            //closed
        }
    }

    @After
    public void stopServer() throws IOException {
        server.close();
        if (client != null) client.close();
    }

    private WlanElmTransport transport(int silenceMillis) {
        return new WlanElmTransport(null, "127.0.0.1", server.getLocalPort(), silenceMillis);
    }

    private static void waitForLoss(ElmTransport elm) throws InterruptedException {
        for (int i = 0; i < 300 && elm.isConnected(); i++) Thread.sleep(10);
        assertFalse(elm.isConnected());
    }

    @Test
    public void readsVersionAndVoltage() throws IOException {
        WlanElmTransport elm = transport(10000);
        ElmCheck check = ElmCheck.run(elm);
        assertEquals("ELM327 v2.3", check.version);
        assertEquals("13.2", check.voltage);
        assertTrue(check.isSupported());
        assertFalse(elm.isConnected());
    }

    @Test
    public void tellsOldVersionsAndOtherDevices() throws IOException {
        version = "ELM327 v1.3a";
        ElmCheck check = ElmCheck.run(transport(10000));
        assertEquals("ELM327 v1.3a", check.version);
        assertFalse(check.isSupported());
        version = "hello";
        check = ElmCheck.run(transport(10000));
        assertNull(check.version);
        assertFalse(check.isSupported());
    }

    @Test
    public void noticesThatTheAdapterCloses() throws Exception {
        WlanElmTransport elm = transport(10000);
        elm.connect();
        assertTrue(elm.isConnected());
        for (int i = 0; i < 300 && client == null; i++) Thread.sleep(10);
        client.close();
        waitForLoss(elm);
    }

    @Test
    public void noticesThatTheAdapterIsSilent() throws Exception {
        silent = true;
        WlanElmTransport elm = transport(200);
        elm.connect();
        //0x00 needs no answer
        elm.getOutputStream().write(0);
        Thread.sleep(400);
        assertTrue(elm.isConnected());
        elm.getOutputStream().write("ati\r".getBytes());
        assertTrue(elm.isConnected());
        waitForLoss(elm);
    }

    @Test
    public void failsWithoutAdapter() throws IOException {
        server.close();
        try {
            transport(10000).connect();
            fail();
        }
        catch (IOException expected) {
            assertFalse(expected.getMessage(), expected.getMessage().contains("127.0.0.1"));
            assertTrue(expected.getMessage(), expected.getMessage().contains("ConnectException"));
        }
    }

    @Test
    public void doesNotTellTheNameOfTheAdapter() {
        try {
            new WlanElmTransport(null, "adapter.invalid", 35000).connect();
            fail();
        }
        catch (IOException expected) {
            assertFalse(expected.getMessage(), expected.getMessage().contains("adapter"));
        }
    }

    @Test
    public void checksHostAndPort() {
        for (String host : new String[]{"192.168.0.10", "wican_1051.local", "obd", "a-b.example"}) {
            assertTrue(host, ElmConnection.isHost(host));
        }
        for (String host : new String[]{"", "192.168.0", "192.168.0.256", "http://obd", "obd:35000", "a b", "-a", "a..b"}) {
            assertFalse(host, ElmConnection.isHost(host));
        }
        assertEquals(35000, ElmConnection.port("35000"));
        assertEquals(1, ElmConnection.port("1"));
        for (String port : new String[]{"", "0", "65536", "99999", "-1", "x"}) assertEquals(port, -1, ElmConnection.port(port));
    }
}
