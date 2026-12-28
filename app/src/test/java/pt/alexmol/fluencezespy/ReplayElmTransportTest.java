package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ReplayElmTransportTest {

    //synthetic, in the format of ElmTrafficLog. Crosses midnight.
    private static final String LOG = "23:59:58.000 # connected\n"
            + "23:59:58.000 > atcra1F8\n23:59:58.000 < OK\n23:59:58.000 < >\n"
            + "23:59:58.000 > atma\n23:59:58.100 < 0000FFFFFE00000F\n23:59:58.100 > \\x00\n"
            + "23:59:58.100 < STOPPED\n23:59:58.100 < >\n"
            + "23:59:58.100 > atsh7E4\n23:59:58.100 < OK\n23:59:58.100 < >\n"
            + "23:59:59.000 > 03222C2C\n23:59:59.000 < 04622C2C00AAAAAA\n23:59:59.000 < >\n"
            + "00:00:01.000 > 03222C2C1\n00:00:01.000 < 04622C2C01AAAAAA\n00:00:01.000 < >\n"
            //a foreign frame, a masked answer and no answer
            + "00:00:02.000 > 03222C2C1\n00:00:02.000 < 017FA8FCFEFE8702\n00:00:02.000 < >\n"
            + "00:00:03.000 > 022181\n00:00:03.000 < 10156181xxxxxxxx\n00:00:03.000 < >\n"
            + "00:00:04.000 > 03222C2C1\n00:00:04.000 < NO DATA\n00:00:04.000 < >\n"
            + "00:00:08.000 # disconnected\n";

    private long clock = 1000;

    private RecordedDrive drive(String log) throws IOException {
        RecordedDrive drive = new RecordedDrive(new StringReader(log)) {
            @Override
            long clockMillis() {
                return clock;
            }
        };
        drive.setConnected(true);
        return drive;
    }

    private static ReplayElmTransport replay(RecordedDrive drive) {
        return new ReplayElmTransport(drive, 0, 0);
    }

    private static String kickDown(ReplayElmTransport elm) {
        return elm.answer("03222c2c1");
    }

    //see DisplayInfo, the device may also be turned between a request and its answer
    @Test
    public void ignoresTheLinesAboutTheDisplay() throws IOException {
        String display = " # Display 1080 x 2400 px, 420 dpi, 411 x 914 dp, portrait, phone view\n";
        RecordedDrive drive = drive("10:00:00.000" + display + "10:00:00.000 > atsh7E4\n10:00:00.000 < OK\n10:00:00.000 < >\n"
                + "10:00:01.000 > 03222C2C\n10:00:01.000" + display + "10:00:01.000 < 04622C2C01AAAAAA\n10:00:01.000 < >\n");
        ReplayElmTransport elm = replay(drive);
        elm.answer("atsh7E4");
        assertEquals("04622C2C01AAAAAA\r\r>", kickDown(elm));
    }

    @Test
    public void givesTheAnswersOfThePosition() throws IOException {
        RecordedDrive drive = drive(LOG);
        ReplayElmTransport elm = replay(drive);
        elm.answer("atcra7XX");
        elm.answer("atsh7E4");
        assertEquals(10000, drive.durationMillis());
        //nothing recorded yet: the first one
        assertEquals("04622C2C00AAAAAA\r\r>", kickDown(elm));
        clock += 2999;
        assertEquals("04622C2C00AAAAAA\r\r>", kickDown(elm));
        clock += 1;
        assertEquals("04622C2C01AAAAAA\r\r>", kickDown(elm));
        //invalid answers are left out
        clock += 60000;
        assertEquals("04622C2C01AAAAAA\r\r>", kickDown(elm));
        assertEquals(10000, drive.positionMillis());
        assertEquals("0000FFFFFE00000F", elm.broadcastFrame("1F8"));
    }

    @Test
    public void refusesWhatWasNotRecorded() throws IOException {
        ReplayElmTransport elm = replay(drive(LOG));
        elm.answer("atsh7E4");
        assertTrue(elm.answer("022181").startsWith("037F2131"));
        assertTrue(elm.answer("03222035").startsWith("037F2231"));
        assertNull(elm.broadcastFrame("654"));
        //the same request to another ECU
        elm.answer("atsh75A");
        assertTrue(elm.answer("03222C2C").startsWith("037F2231"));
    }

    @Test
    public void changesPositionAndSpeed() throws IOException {
        RecordedDrive drive = drive(LOG);
        clock += 1000;
        drive.setSpeed(4);
        clock += 1000;
        assertEquals(5000, drive.positionMillis());
        drive.setPlaying(false);
        clock += 1000;
        assertEquals(5000, drive.positionMillis());
        drive.moveTo(-1);
        assertEquals(0, drive.positionMillis());
        drive.moveTo(99999);
        assertEquals(10000, drive.positionMillis());
    }

    @Test
    public void waitsForTheConnection() throws IOException {
        RecordedDrive drive = drive(LOG);
        ReplayElmTransport elm = replay(drive);
        elm.close();
        clock += 1000;
        assertEquals(0, drive.positionMillis());
        ReplayElmTransport next = replay(drive);
        next.connect();
        clock += 1000;
        assertEquals(1000, drive.positionMillis());
        next.close();
        clock += 1000;
        assertEquals(1000, drive.positionMillis());
    }

    @Test
    public void startsAgainAtTheEnd() throws IOException {
        RecordedDrive drive = drive(LOG);
        assertTrue(drive.isPlaying());
        clock += 20000;
        assertFalse(drive.isPlaying());
        drive.setPlaying(true);
        assertTrue(drive.isPlaying());
        assertEquals(0, drive.positionMillis());
    }

    @Test
    public void refusesOtherFiles() {
        try {
            drive("hello\n12:00:00.000 # connecting\n");
            fail();
        }
        catch (IOException expected) {
            assertEquals("No recorded answers", expected.getMessage());
        }
    }
}
