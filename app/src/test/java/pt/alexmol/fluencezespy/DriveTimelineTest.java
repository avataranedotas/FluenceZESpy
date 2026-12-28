package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class DriveTimelineTest {

    //invented
    private final StringBuilder log = new StringBuilder("10:00:00.000 # connected\n");

    private DriveTimelineTest answer(int second, String header, String request, String... frames) {
        String time = String.format(Locale.US, "10:%02d:%02d.000 ", second / 60, second % 60);
        log.append(time).append("> atsh").append(header).append('\n').append(time).append("< OK\n").append(time).append("< >\n");
        log.append(time).append("> ").append(request).append('\n');
        for (String frame : frames) log.append(time).append("< ").append(frame).append('\n');
        log.append(time).append("< >\n");
        return this;
    }

    private DriveTimelineTest eco(int second, int value) {
        return answer(second, "7E4", "032234521", "046234520" + value + "AAAAAA");
    }

    private DriveTimelineTest kickDown(int second, int value) {
        return answer(second, "7E4", "03222C2C1", "04622C2C0" + value + "AAAAAA");
    }

    private DriveTimelineTest cruise(int second, int value) {
        return answer(second, "7E4", "0322204C1", "0462204C0" + value + "AAAAAA");
    }

    private DriveTimelineTest lights(int second, String value) {
        return answer(second, "743", "0221103", "1013611000000000", "21" + value + "000000000000", "2200000000000000");
    }

    //like "0 ECO 1-3", in seconds
    private String timeline() throws IOException {
        StringBuilder text = new StringBuilder();
        for (DriveTimeline.Section section : new RecordedDrive(new StringReader(log.toString())).timeline().sections) {
            if (text.length() > 0) text.append(", ");
            text.append(section.line).append(' ').append(section.state).append(' ')
                    .append(section.start / 1000).append('-').append(section.end / 1000);
        }
        return text.toString();
    }

    @Test
    public void drawsTheKickDownOverTheEcoMode() throws IOException {
        eco(1, 1).kickDown(1, 0).kickDown(2, 1).eco(3, 1).kickDown(3, 1).kickDown(4, 0).eco(5, 0).eco(6, 0);
        assertEquals("0 ECO 1-5, 0 OFF 5-6, 0 KICK_DOWN 2-4", timeline());
    }

    @Test
    public void leavesAGapWhereNothingWasRead() throws IOException {
        eco(1, 1).eco(2, 1).eco(60, 1).eco(61, 1).kickDown(70, 0);
        assertEquals("0 ECO 1-3, 0 ECO 60-62", timeline());
    }

    @Test
    public void showsTheLights() throws IOException {
        lights(0, "00").lights(10, "02").lights(20, "02").lights(32, "01").lights(42, "02").kickDown(60, 0);
        assertEquals("1 OFF 0-10, 1 LOW_BEAM 10-32, 1 HIGH_BEAM 32-42, 1 LOW_BEAM 42-52", timeline());
    }

    @Test
    public void leavesOutTheStandby() throws IOException {
        cruise(0, 5).cruise(1, 4).cruise(2, 5).cruise(3, 2).cruise(4, 1).cruise(5, 0).cruise(6, 0);
        assertEquals("2 OFF 0-1, 2 CRUISE_CONTROL 1-2, 2 OFF 2-4, 2 SPEED_LIMITER 4-5, 2 OFF 5-6", timeline());
    }

    @Test
    public void ignoresRefusedRequests() throws IOException {
        answer(1, "743", "0221103", "037F218000000000").kickDown(5, 0);
        assertEquals("", timeline());
    }
}
