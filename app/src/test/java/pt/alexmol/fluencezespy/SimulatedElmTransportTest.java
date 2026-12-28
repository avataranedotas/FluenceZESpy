package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class SimulatedElmTransportTest {

    private final SimulatedElmTransport elm = new SimulatedElmTransport(0, 0);

    //sends the text and returns all that is available after it
    private String send(String text) throws IOException {
        elm.getOutputStream().write(text.getBytes());
        StringBuilder answer = new StringBuilder();
        while (elm.getInputStream().available() > 0) answer.append((char) elm.getInputStream().read());
        return answer.toString();
    }

    @Test
    public void answersLikeAnElm327() throws IOException {
        elm.connect();

        assertEquals("", send("\0"));
        assertEquals("atws\r\r\rELM327 v1.5\r\r>", send("atws\r"));
        assertEquals("ate0\rOK\r\r>", send("ate0\r"));
        assertEquals("OK\r\r>", send("ats0\r"));
        assertEquals("?\r\r>", send("atxyz\r"));

        send("atcra7bb\r");
        send("atsh79b\r");
        assertEquals("100A6166000C0159\r21007800E1AAAAAA\r\r>", send("022166\r"));
        //wrong header for the filter
        send("atsh75A\r");
        assertEquals("NO DATA\r\r>", send("022166\r"));
    }

    @Test
    public void refusesUnknownRequests() throws IOException {
        elm.connect();
        send("ate0\r");
        send("atcra7EC\r");
        send("atsh7E4\r");
        assertEquals("037F2131AAAAAAAA\r\r>", send("0221FF\r"));
        assertEquals("037F2231AAAAAAAA\r\r>", send("03223204\r"));
        assertEquals("037F1011AAAAAAAA\r\r>", send("021003\r"));
        assertEquals("046233B13AAAAAAA\r\r>", send("032233B1\r"));
    }

    @Test
    public void answersTheRequestsForTheLog() throws IOException {
        elm.connect();
        send("ate0\r");
        send("ats0\r");
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            send("atcra" + request.ecu.responseId + "\r");
            send("atsh" + request.ecu.requestId + "\r");
            String answer = send("0" + request.data.length() / 2 + request.data + "\r");
            //the first digits are the length, of a single or of the first of several frames
            String expected = (request.data.startsWith("21") ? "61" : "62") + request.data.substring(2);
            assertTrue(answer, answer.startsWith(expected, 2) || answer.startsWith(expected, 4));
            if (request.minLength < 8) assertEquals(answer, request.minLength, Integer.parseInt(answer.substring(0, 2), 16));
        }
    }

    @Test
    public void monitorsUntilTheNextCharacter() throws IOException {
        elm.connect();
        send("ate0\r");
        send("atcra1fd\r");
        assertEquals("3C00000000000000\r", send("atma\r"));
        assertEquals("STOPPED\r\r>", send("\0"));
        assertEquals("", send("\0"));
    }

    @Test
    public void isClosedForGood() throws IOException {
        assertFalse(elm.isConnected());
        elm.connect();
        assertTrue(elm.isConnected());
        elm.close();
        assertFalse(elm.isConnected());
        try {
            elm.getInputStream().available();
            fail();
        }
        catch (IOException expected) {
        }
        try {
            elm.connect();
            fail();
        }
        catch (IOException expected) {
        }
    }

    @Test(timeout = 10000)
    public void closeAbortsConnect() throws Exception {
        final SimulatedElmTransport slow = new SimulatedElmTransport(60000, 0);
        Thread closer = new Thread() {
            @Override
            public void run() {
                slow.close();
            }
        };
        closer.start();
        try {
            slow.connect();
            fail();
        }
        catch (IOException expected) {
        }
        closer.join();
    }
}
