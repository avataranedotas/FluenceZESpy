package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** EcuScan against the simulated ELM327. */
public class EcuScanTest {

    private static class Car extends SimulatedElmTransport {

        final List<String> commands = new ArrayList<String>();
        final Set<String> silent = new HashSet<String>();       //request ids
        final Set<String> missing = new HashSet<String>();      //frames
        String version = "ELM327 v1.5";
        String foreignFrame = null;     //among the answers to 7DF

        Car() {
            super(0, 0);
        }

        @Override
        String answer(String text) {
            commands.add(text);
            String answer = super.answer(text).replace("ELM327 v1.5", version);
            boolean functional = commands.lastIndexOf("atsh7DF") > commands.lastIndexOf("ath0");
            return functional && text.equals("022180") && foreignFrame != null ? foreignFrame + "\r" + answer : answer;
        }

        @Override
        String responseFrames(String header, String request) {
            return silent.contains(header) ? null : super.responseFrames(header, request);
        }

        @Override
        String broadcastFrame(String id) {
            return missing.contains(id) ? null : super.broadcastFrame(id);
        }
    }

    private static EcuScan scan(ElmTransport car) throws IOException {
        return EcuScan.run(car, (done, total) -> { });
    }

    private static EcuScan.Answer answer(EcuScan scan, String name) {
        for (EcuScan.Answer answer : scan.answers) if (answer.address.name.equals(name)) return answer;
        throw new AssertionError(name);
    }

    @Test
    public void findsTheEcusAndReadsAllValues() throws IOException {
        Car car = new Car();
        EcuScan scan = scan(car);
        assertEquals("14.2", scan.voltage);
        assertEquals(EcuScan.ADDRESSES.size(), scan.answers.size());
        assertEquals(6, scan.answered());
        assertEquals("SIM00", answer(scan, "LBC").part);
        assertEquals(EcuScan.State.ANSWERED, answer(scan, "LBC").state);
        assertEquals(EcuScan.State.SILENT, answer(scan, "Airbag").state);
        assertEquals(new TreeSet<String>(Arrays.asList("1F8", "42E", "427", "654", "1FD")), scan.frames);
        assertEquals(new TreeSet<String>(Arrays.asList("763", "765", "77E", "7BB", "7EC")), scan.functional);

        int asked = 0;
        for (EcuScan.Answer answer : scan.answers) {
            assertEquals(answer.address.name, answer.valuesAsked, answer.valuesRead);
            asked += answer.valuesAsked;
        }
        assertEquals(KangooSignals.REQUESTS.size(), asked);
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            assertTrue(request.data, car.commands.contains("0" + request.data.length() / 2 + request.data));
        }
        assertFalse(car.isConnected());
    }

    @Test
    public void ignoresOtherFramesAmongTheAnswersToTheBroadcastAddress() throws IOException {
        Car car = new Car();
        car.foreignFrame = "715017F000000000000";
        car.silent.add("7E4");
        assertEquals(new TreeSet<String>(Arrays.asList("763", "765", "77E", "7BB")), scan(car).functional);
        car = new Car();
        car.foreignFrame = "7EC037F218000000000";
        car.silent.add("7E4");
        assertTrue(scan(car).functional.contains("7EC"));
    }

    @Test
    public void onlySendsReadRequests() throws IOException {
        Car car = new Car();
        scan(car);
        for (String command : car.commands) assertTrue(command, BTELMAsyncTask.isAllowed(command + "\r"));
    }

    @Test
    public void reportsMissingFramesAndSilentEcus() throws IOException {
        Car car = new Car();
        car.missing.addAll(Arrays.asList("1F8", "42E"));
        car.silent.add("7E4");
        EcuScan scan = scan(car);
        assertEquals(new TreeSet<String>(Arrays.asList("427", "654", "1FD")), scan.frames);
        assertEquals(EcuScan.State.SILENT, answer(scan, "EVC").state);
        assertEquals(0, answer(scan, "EVC").valuesAsked);
        assertTrue(answer(scan, "LBC").valuesRead > 0);
    }

    @Test
    public void endsWithASleepingCar() throws IOException {
        Car car = new Car();
        car.missing.addAll(Arrays.asList("1F8", "42E", "427", "654", "1FD"));
        for (KangooSignals.Ecu ecu : KangooSignals.Ecu.values()) car.silent.add(ecu.requestId);
        car.silent.add("74D");
        EcuScan scan = scan(car);
        assertEquals(0, scan.answered());
        assertTrue(scan.frames.isEmpty());
        assertTrue(scan.functional.isEmpty());
    }

    @Test
    public void doesNotAskWithAnUnsuitableAdapter() throws IOException {
        Car car = new Car();
        car.version = "ELM327 v1.3";
        assertFalse(scan(car).isSupported());
        for (String command : car.commands) assertTrue(command, command.startsWith("at"));
        car = new Car();
        car.version = "modem";
        assertNull(scan(car).version);
    }

    @Test
    public void canBeAborted() throws Exception {
        final Car car = new Car();
        try {
            EcuScan.run(car, (done, total) -> {
                if (done == 3) car.close();
            });
            fail();
        }
        catch (IOException e) {
            assertFalse(car.isConnected());
        }
    }

    @Test
    public void understandsTheAnswers() {
        assertEquals(EcuScan.State.REFUSED, EcuScan.state("037F2112AAAAAAAA", "2180"));
        assertEquals(EcuScan.State.ANSWERED, EcuScan.state("101A618053494D30", "2180"));
        assertEquals(EcuScan.State.ANSWERED, EcuScan.state("0562900501AAAAAA", "229005"));
        assertEquals(EcuScan.State.SILENT, EcuScan.state("NO DATA", "2180"));
        assertEquals(EcuScan.State.SILENT, EcuScan.state("CAN ERROR", "2180"));
        assertEquals(EcuScan.State.SILENT, EcuScan.state("", "2180"));
        assertNull(EcuScan.partNumber(null));
    }

    //any frame may contain a vehicle identification number
    @Test
    public void masksUnfilteredFramesInTheLog() throws IOException {
        StringWriter text = new StringWriter();
        Car car = new Car();
        scan(new LoggingElmTransport(car, new ElmTrafficLog(text)));
        boolean masked = false;
        boolean open = false;
        for (String line : text.toString().split("\n")) {
            if (line.contains("> atcf000")) open = true;
            else if (line.contains("> atcra")) open = false;
            else if (open && line.matches(".* < [0-9A-F]{3}.{16}")) {
                assertTrue(line, line.matches(".* < [0-9A-F]{3}x{16}"));
                masked = true;
            }
        }
        assertTrue(masked);
        assertTrue(text.toString().contains("< 101A6180"));
    }
}
