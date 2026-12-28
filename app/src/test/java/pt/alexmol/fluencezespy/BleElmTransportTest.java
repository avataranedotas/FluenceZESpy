package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** BleElmTransport and ElmCheck with a simulated adapter. */
public class BleElmTransportTest {

    private final FakeBleLink link = new FakeBleLink(new SimulatedElmTransport(0, 0), 20, 5);

    @Test
    public void readsTheVersionInSmallPackets() throws IOException {
        FakeBleLink link = new FakeBleLink(new SimulatedElmTransport(0, 0) {
            @Override
            String answer(String text) {
                return text.equals("ati") ? "ELM327 v1.5\r\r>" : super.answer(text);
            }
        }, 3, 2);
        ElmCheck check = ElmCheck.run(new BleElmTransport(link));
        assertEquals("ELM327 v1.5", check.version);
        assertTrue(check.isSupported());
        assertEquals(3, link.longestReceived);
        assertEquals(3, link.longestSent);
    }

    @Test
    public void noticesTheLoss() throws IOException {
        BleElmTransport transport = new BleElmTransport(link);
        transport.connect();
        assertTrue(transport.isConnected());
        link.lose();
        assertFalse(transport.isConnected());
        try {
            transport.getOutputStream().write(13);
            fail();
        }
        catch (IOException expected) {
        }
    }

    @Test
    public void noticesAnAdapterThatNoLongerAnswers() throws Exception {
        BleElmTransport transport = new BleElmTransport(link, 100);
        transport.connect();
        link.silent = true;
        //0x00 may have no answer
        transport.getOutputStream().write(0);
        Thread.sleep(200);
        assertTrue(transport.isConnected());
        transport.getOutputStream().write("ati\r".getBytes());
        assertTrue(transport.isConnected());
        Thread.sleep(200);
        assertFalse(transport.isConnected());
    }

    @Test
    public void canNotBeUsedAfterClose() throws IOException {
        BleElmTransport transport = new BleElmTransport(link);
        transport.close();
        try {
            transport.connect();
            fail();
        }
        catch (IOException expected) {
        }
        assertFalse(transport.isConnected());
    }

    //closed by another thread while the link is being opened
    @Test
    public void closeDuringConnect() throws IOException {
        final BleElmTransport[] transport = {null};
        final boolean[] closed = {false};
        transport[0] = new BleElmTransport(new BleLink() {
            @Override
            public void open(Listener listener) {
                transport[0].close();
                closed[0] = false;
            }

            @Override
            public int maxPacket() {
                return 20;
            }

            @Override
            public void send(byte[] packet) {
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        });
        try {
            transport[0].connect();
            fail();
        }
        catch (IOException expected) {
        }
        assertFalse(transport[0].isConnected());
        assertTrue(closed[0]);
    }
}
