package pt.alexmol.fluencezespy;

import android.content.ContextWrapper;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Runs the real protocol code, BTELMAsyncTask.doInBackground(), against the simulated ELM327.
 * SystemClock.sleep() returns at once here, see testOptions in build.gradle.
 */
public class ElmProtocolTest {

    //records the commands. The clock stands still at full acceleration: 50 km/h, 43 kW, 371.4 V
    static class TestElm extends SimulatedElmTransport {

        final List<String> commands = new ArrayList<String>();

        TestElm() {
            super(0, 0);
        }

        //the diagnostic requests among the commands
        List<String> requests() {
            List<String> requests = new ArrayList<String>();
            for (String command : commands) if (!command.startsWith("at")) requests.add(command);
            return requests;
        }

        @Override
        long elapsedMillis() {
            return 10000L;
        }

        @Override
        String answer(String text) {
            commands.add(text);
            return super.answer(text);
        }
    }

    //records the events and messages, which go to the main thread in the app
    static class TestTask extends BTELMAsyncTask {

        final ElmTransport elm;
        final List<int[]> events = Collections.synchronizedList(new ArrayList<int[]>());
        final List<String> messages = Collections.synchronizedList(new ArrayList<String>());
        //so long that the speed is not read again within a cycle
        long speedInterval = 1000000L;
        volatile boolean stop = false;

        TestTask(ElmTransport elm) {
            super(new ContextWrapper(null), null); //its getString() returns null
            this.elm = elm;
            simulation = true;
        }

        @Override
        void onPreExecute() {
        }

        @Override
        ElmTransport createTransport() {
            return elm;
        }

        @Override
        long speedIntervalMillis() {
            return speedInterval;
        }

        @Override
        void publishProgress(int indice, int dado) {
            events.add(new int[]{indice, dado});
            //step 23 is the end of a cycle, but it is only reported once a second
            if (indice == 0 && dado == 23) stop = endOfCycle();
        }

        //returns whether to stop
        boolean endOfCycle() {
            return true;
        }

        @Override
        boolean isCancelled() {
            return stop || super.isCancelled();
        }

        @Override
        void tostax(String mensagem) {
            messages.add(mensagem);
        }

        @Override
        void tostalongax(String mensagem) {
            messages.add(mensagem);
        }

        //the last value, null if there was none
        Integer value(int indice) {
            Integer value = null;
            for (int[] event : events) if (event[0] == indice) value = event[1];
            return value;
        }

        List<Integer> values(int indice) {
            List<Integer> values = new ArrayList<Integer>();
            for (int[] event : events) if (event[0] == indice) values.add(event[1]);
            return values;
        }
    }

    @Before
    public void setUp() {
        BTELMAsyncTask.setPausaMain(false);
        BTELMAsyncTask.backGroundMode = false;
    }

    private static TestTask runOneCycle(ElmTransport elm) {
        TestTask task = new TestTask(elm);
        task.doInBackground();
        return task;
    }

    //the first cycle and the next one, which reads what the first one leaves out
    private static TestTask runTwoCycles(ElmTransport elm) {
        return runPasses(elm, new ArrayList<List<String>>(), 2);
    }

    //also adds the commands of each pass, whether it was reported or not
    private static TestTask runPasses(final ElmTransport elm, final List<List<String>> passes, final int count) {
        TestTask task = new TestTask(elm) {
            private int started = 0;
            private int before = 0;

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                //the start of a pass
                if (indice != 0 || dado != 21) return;
                if (elm instanceof TestElm) {
                    List<String> commands = ((TestElm) elm).commands;
                    if (started > 0 && started <= count) {
                        passes.add(new ArrayList<String>(commands.subList(before, commands.size())));
                    }
                    before = commands.size();
                }
                if (++started > count) stop = true;
            }

            @Override
            boolean endOfCycle() {
                return false;
            }
        };
        task.doInBackground();
        return task;
    }

    private static void assertValue(TestTask task, int indice, int expected) {
        assertEquals("index " + indice, Integer.valueOf(expected), task.value(indice));
    }


    //****************************************************************************************
    // Commands
    //****************************************************************************************

    private static final String[] INIT = {"atws", "ate0", "ats0", "atsp6", "atat1", "atcaf0",
            "atfcsh79b", "atfcsd300000", "atfcsm1"};

    //the log changes nothing in the traffic and contains all commands, but not the VIN
    @Test
    public void trafficLogOfTheFirstCycle() {
        TestElm plain = new TestElm();
        runOneCycle(plain);
        TestElm logged = new TestElm();
        StringWriter text = new StringWriter();
        runOneCycle(new LoggingElmTransport(logged, new ElmTrafficLog(text)));
        assertEquals(plain.commands, logged.commands);

        logged = new TestElm();
        text = new StringWriter();
        TestTask task = runTwoCycles(new LoggingElmTransport(logged, new ElmTrafficLog(text)));
        assertValue(task, KangooSignals.Index.VIN_3 + KangooSignals.EVENT_OFFSET, 'S');

        List<String> sent = new ArrayList<String>();
        for (String line : text.toString().split("\n")) {
            if (line.contains(" > ") && !line.endsWith("\\x00")) sent.add(line.substring(line.indexOf('>') + 2));
        }
        assertEquals(logged.commands, sent);
        assertTrue(text.toString().contains("< 10156181xxxxxxxx\n"));
        //"SIMU" and "LATED", the start of the VIN of the simulation
        assertFalse(text.toString().contains("53494D55"));
        assertFalse(text.toString().contains("4C41544544"));
        assertTrue(text.toString().contains("< 0462200E"));
    }

    //the first cycle, in which everything is read but the journal and the identification
    @Test
    public void sendsTheCommandsInOrder() {
        TestElm elm = new TestElm();
        runOneCycle(elm);

        List<String> expected = new ArrayList<String>(Arrays.asList(INIT));
        for (String id : new String[]{"1F8", "42E", "427", "654", "1FD"}) {
            expected.add("atcra" + id);
            expected.add("atma");
        }
        String[] requests = {
                "7E4 7EC 03222050", "7E4 7EC 03222C2C", "7E4 7EC 0322202E", "7E4 7EC 0322200F",
                "75A 77E 0322301C", "75A 77E 0322301D", "75A 77E 0322300E",
                "7E4 7EC 0322200E", "7E4 7EC 03223452", "7E4 7EC 0322204C", "7E4 7EC 03222035",
                "79B 7BB 022101", "79B 7BB 022103", "7E4 7EC 0322332C",
                "7E4 7EC 032233DC", "7E4 7EC 032233DD", "7E4 7EC 032233DE",
                "7E4 7EC 03223347", "75A 77E 03223013", "7E4 7EC 0322336C", "743 763 022118",
                "7E4 7EC 03222006",
                "79B 7BB 022104", "79B 7BB 022161", "79B 7BB 022166", "79B 7BB 022141",
                "79B 7BB 022142", "79B 7BB 022107",
                "7E4 7EC 03223307", "7E4 7EC 0322330C", "7E4 7EC 032233B1", "7E4 7EC 032233EE",
                "743 763 022119", "743 763 02211A",
                "75A 77E 03223018", "75A 77E 0322302B", "75A 77E 0322302C"};
        String ecu = "";
        for (String request : requests) {
            String[] parts = request.split(" "); //request id, answer id, data
            //the settings are only sent if they change
            if (!ecu.equals(parts[0])) expected.addAll(Arrays.asList("atcra" + parts[1], "atsh" + parts[0]));
            ecu = parts[0];
            expected.add(parts[2]);
        }
        assertEquals(expected, elm.commands);
    }

    private static final List<String> POSTPONED = Arrays.asList("022180", "022181", "03223375",
            "032233D4", "032233D5", "032233D6", "032233D7", "032233D8", "032233D9",
            "03223411", "03223412", "03223413", "03223414", "03223416");

    //what hardly ever changes must not hold up the other values, but comes right after them, and only once
    @Test
    public void readsTheJournalAndTheIdentificationInTheSecondCycle() {
        List<List<String>> passes = new ArrayList<List<String>>();
        runPasses(new TestElm(), passes, 3);
        assertEquals(3, passes.size());
        for (String request : POSTPONED) assertFalse(request, passes.get(0).contains(request));
        List<String> second = new ArrayList<String>(passes.get(1));
        //the only long answer that does not come from the battery, whose flow control is set at the start
        assertEquals("atfcsh7E4", second.get(second.indexOf("022181") - 1));
        second.retainAll(POSTPONED);
        assertEquals(POSTPONED, second);
        for (String command : passes.get(2)) {
            for (String request : POSTPONED) assertFalse(command, command.startsWith(request));
        }
        //the first two cycles together read everything
        List<String> both = new ArrayList<String>(passes.get(0));
        both.addAll(passes.get(1));
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            assertTrue(request.data, count(both, request.data) > 0);
        }
    }

    //the high speed mode leaves them out, they are read when it ends
    @Test
    public void readsWhatIsPostponedAfterTheHighSpeedMode() {
        final TestElm car = new TestElm();
        final List<List<String>> cycles = new ArrayList<List<String>>();
        final boolean[] fast = {false};
        TestTask task = new TestTask(car) {
            private int started = 0;

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                if (indice != 0 || dado != 21) return;
                started++;
                if (started > 1) cycles.add(car.requests());
                car.commands.clear();
                //on after the first pass, off after the second one
                if (started == 2) onBusEvent(new MainTaskResultEvent(6));
                if (started == 3) onBusEvent(new MainTaskResultEvent(7));
                if (started == 4) stop = true;
            }

            @Override
            boolean endOfCycle() {
                return false;
            }
        };
        task.doInBackground();
        for (String request : POSTPONED) {
            assertFalse(request, cycles.get(0).contains(request));
            assertFalse(request, cycles.get(1).contains(request));
            assertTrue(request, cycles.get(2).contains(request));
        }
    }

    private static final List<String> FAST_REQUESTS =
            Arrays.asList("032220501", "03222C2C1", "0322202E1", "0322200F1", "0322301C1", "0322301D1", "0322300E1");

    //the requests of the last reported cycle, after the first two passes, which read everything
    private static List<String> secondCycle(final boolean highSpeed, final long elapsed) {
        final TestElm car = new TestElm() {
            @Override
            long elapsedMillis() {
                return elapsed;
            }
        };
        TestTask task = new TestTask(car) {
            private boolean second = false;
            private int passes = 0;

            @Override
            void publishProgress(int indice, int dado) {
                if (indice == 0 && dado == 21) passes++;
                //only the last one counts
                if (second && indice == 0 && dado == 21) car.commands.clear();
                super.publishProgress(indice, dado);
            }

            @Override
            boolean endOfCycle() {
                if (second) return true;
                if (passes < 2) return false;
                second = true;
                if (highSpeed) onBusEvent(new MainTaskResultEvent(6));
                return false;
            }
        };
        task.doInBackground();
        return car.requests();
    }

    @Test
    public void readsTheBatteryAndTheKeyEverySecond() {
        List<String> expected = new ArrayList<String>(FAST_REQUESTS);
        expected.add("0322200E1");
        expected.add("032234521");
        expected.add("0322204C1");
        expected.add("032220351");
        //the first cycle has told how many lines there are
        expected.add("0221018");
        expected.add("0221036");
        assertEquals(expected, secondCycle(false, 10000L));
    }

    //between all slower frames and requests
    @Test
    public void readsTheSpeedInBetween() {
        TestElm elm = new TestElm();
        TestTask task = new TestTask(elm);
        task.speedInterval = 0L;
        task.doInBackground();

        int slower = 0;
        for (String command : elm.requests()) {
            if (command.matches("03(222050|222C2C|22202E|22200F|223452)1?")) slower = 0;
            else slower++;
            //the three fast requests to the inverter are not interrupted
            assertTrue(command, slower <= 3);
        }
        //the number of lines is known after the first time
        int speeds = Collections.frequency(elm.requests(), "032220501");
        assertEquals(1, Collections.frequency(elm.requests(), "03222050"));
        assertTrue("" + speeds, speeds > 25);
        int currents = Collections.frequency(elm.requests(), "0322301D1");
        assertTrue("" + currents, currents > 12 && currents < speeds);
        assertValue(task, 197, 48 * 64); //the last request
    }

    //the first cycle takes about ten seconds, the values must not appear only at its end
    @Test
    public void refreshesTheScreenDuringTheFirstCycle() {
        TestTask task = new TestTask(new TestElm());
        task.speedInterval = 0L;
        task.doInBackground();

        int green = -1, soc = -1, afterSoc = -1, last = -1;
        for (int i = 0; i < task.events.size(); i++) {
            int[] event = task.events.get(i);
            if (event[0] == 1 && event[1] == 2) green = i;
            if (event[0] == 115 && soc < 0) soc = i;
            if (event[0] == 3) {
                assertTrue("not before the car answers", green >= 0);
                if (soc >= 0 && afterSoc < 0) afterSoc = i;
            }
            if (event[0] == 197) last = i;
        }
        assertTrue(soc + " " + afterSoc + " " + last, soc < afterSoc && afterSoc < last);
        //right after the battery, before the cells and the texts
        for (int i = soc; i < afterSoc; i++) assertTrue(task.events.get(i)[0] < 501);
    }

    //what the ELM327 Identifier reported for the two adapters, the ids and data left out
    private static final String BOTH_ADAPTERS = "atws|ate0|ats0|atsp6|atat1|atcaf0|atfcsh...|atfcsd......|atfcsm1"
            + "|atcra...|atsh...|atma";

    //several cycles with an adapter of this version
    private static TestElm runCycles(final String version, final int count) {
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text);
                //the X is new in version 2.0
                if (text.equals("atcra7XX") && version.equals("v1.5")) return "?\r\r>";
                return answer.replace("v1.5", version);
            }
        };
        TestTask task = new TestTask(elm) {
            private int cycles = 0;

            @Override
            boolean endOfCycle() {
                return ++cycles >= count;
            }
        };
        task.speedInterval = 0L;
        task.doInBackground();
        assertValue(task, 223, 5000);
        assertValue(task, 139, 225);
        assertValue(task, 197, 48 * 64);
        assertValue(task, KangooSignals.Index.VIN_3 + KangooSignals.EVENT_OFFSET, 'S');
        for (String command : elm.commands) {
            if (command.startsWith("at")) assertTrue(command, command.matches(BOTH_ADAPTERS));
        }
        return elm;
    }

    @Test
    public void usesOneFilterForAllEcusSinceVersion2() {
        TestElm vlink = runCycles("v2.3", 2);
        assertTrue(vlink.commands.contains("atcra7XX"));
        for (String id : new String[]{"7BB", "7EC", "77E"}) assertFalse(vlink.commands.contains("atcra" + id));

        TestElm konnwei = runCycles("v1.5", 2);
        assertFalse(konnwei.commands.contains("atcra7XX"));
        assertTrue(konnwei.commands.contains("atcra7BB"));
    }

    @Test
    public void fallsBackIfTheCommonFilterIsRefused() {
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text).replace("v1.5", "v2.3");
                return text.equals("atcra7XX") ? "?\r\r>" : answer;
            }
        };
        TestTask task = runOneCycle(elm);
        assertEquals(1, Collections.frequency(elm.commands, "atcra7XX"));
        assertValue(task, 223, 5000);
        assertValue(task, 113, 115778);
        assertValue(task, 197, 48 * 64);
    }

    private static List<String> clusterRequests(final String clusterAnswer) {
        final List<String> requests = new ArrayList<String>();
        TestElm elm = new TestElm() {
            private String header = "";

            @Override
            String answer(String text) {
                String answer = super.answer(text);
                if (text.startsWith("atsh")) header = text.substring(4);
                if (text.startsWith("at") || !header.equals("743")) return answer;
                requests.add(text);
                return clusterAnswer != null ? clusterAnswer : answer;
            }
        };
        TestTask task = new TestTask(elm);
        task.trafficLog = new ElmTrafficLog(new StringWriter());
        task.doInBackground();
        return requests;
    }

    //the other values must not wait for a cluster that does not answer
    @Test
    public void asksASilentClusterOnlyOnce() {
        List<String> all = Arrays.asList("022118", "022119", "02211A", "02211C", "022113", "022111", "022110");
        assertEquals(all, clusterRequests(null));
        assertEquals(all, clusterRequests("037F2180AAAAAAAA\r\r>"));
        assertEquals(Arrays.asList("022118"), clusterRequests("NO DATA\r\r>"));
    }

    //the logged requests of each cycle, with ten seconds but no minute between them
    private static List<List<String>> loggedCycles(int count, final boolean highSpeed, final String silentHeader) {
        final List<List<String>> cycles = new ArrayList<List<String>>();
        final TestElm car = new TestElm() {
            private String header = "";

            @Override
            String answer(String text) {
                String answer = super.answer(text);
                if (text.startsWith("atsh")) header = text.substring(4);
                return !text.startsWith("at") && header.equals(silentHeader) ? "NO DATA\r\r>" : answer;
            }
        };
        final int last = count;
        TestTask task = new TestTask(car) {
            @Override
            boolean endOfCycle() {
                cycles.add(car.requests());
                car.commands.clear();
                if (highSpeed) onBusEvent(new MainTaskResultEvent(6));
                return cycles.size() >= last;
            }
        };
        task.trafficLog = new ElmTrafficLog(new StringWriter());
        task.doInBackground();
        return cycles;
    }

    private static int count(List<String> requests, String data) {
        int count = 0;
        for (String request : requests) if (request.startsWith("0" + data.length() / 2 + data)) count++;
        return count;
    }

    //the driving values must not wait for all of them at once
    @Test
    public void readsTheHistoryOnceAndOneByOne() {
        List<KangooSignals.Request> once = new ArrayList<KangooSignals.Request>();
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            if (request.cycle == KangooSignals.Cycle.ONCE) once.add(request);
        }
        assertEquals(4, once.size());
        //only one cycle per second is reported, so there can be more than one pass between two of them
        List<String> all = new ArrayList<String>();
        for (List<String> cycle : loggedCycles(3, false, null)) all.addAll(cycle);
        int previous = -1;
        for (KangooSignals.Request request : once) {
            assertTrue(request.data, count(all, request.data) <= 1);
            for (int i = 0; i < all.size(); i++) {
                if (!all.get(i).startsWith("03" + request.data)) continue;
                if (previous >= 0) assertTrue(count(all.subList(previous, i), KangooSignals.KICK_DOWN.data) > 0);
                previous = i;
            }
        }
        assertEquals(1, count(all, once.get(0).data));
        assertEquals(1, count(all, once.get(1).data));
    }

    //also without a log, but not again in the next cycles
    @Test
    public void readsTheJournalOfTheCar() {
        TestTask task = runTwoCycles(new TestElm());
        int[] values = Journal.empty();
        for (int[] event : task.events) {
            int position = event[0] - KangooSignals.EVENT_JOURNAL;
            if (position >= 0 && position < Journal.SIZE) values[position] = event[1];
        }
        for (int value : values) assertTrue(value != KangooValues.UNKNOWN);
        Journal journal = new Journal(values, 42);
        assertEquals(45720.0, journal.odometer(0), 0.0);
        assertEquals(45678.0, journal.dashboardOdometer(0), 0.0);
        assertEquals(5.9, journal.energy(Journal.BATTERY_ENERGY, 0), 1e-9);
        assertEquals(Arrays.asList("Charging cable plugged in", "Selector lever not in P"), journal.refusals());

        for (String request : secondCycle(false, 10000L)) assertFalse(request, request.contains("2233D4"));
    }

    @Test
    public void highSpeedModeLeavesOutTheLoggedRequests() {
        List<String> second = loggedCycles(2, true, null).get(1);
        assertFalse(second.isEmpty());
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            assertEquals(request.data, 0, count(second, request.data));
        }
    }

    //only the silent ECU is left out
    @Test
    public void asksASilentBodyControllerOnlyOnce() {
        List<String> first = loggedCycles(1, false, "745").get(0);
        assertEquals(0, count(first, "22FD02"));
        assertEquals(1, count(first, "2118"));
        assertEquals(1, count(loggedCycles(1, false, null).get(0), "22FD02"));
    }

    //also without the log, where the odometer is the only value of the cluster
    @Test
    public void asksASilentClusterOnlyOnceAMinute() {
        List<List<String>> cycles = loggedCycles(2, false, "743");
        assertEquals(1, count(cycles.get(0), "2118"));
        assertEquals(0, count(cycles.get(0), "2119"));
        assertEquals(0, count(cycles.get(1), "2118"));
    }

    //some adapters say OK to everything
    @Test
    public void fallsBackIfTheCommonFilterDoesNotWork() {
        TestElm elm = new TestElm() {
            private boolean common = false;

            @Override
            String answer(String text) {
                if (text.startsWith("atcra")) common = text.equals("atcra7XX");
                String answer = super.answer(text).replace("v1.5", "v2.3");
                return common && !text.startsWith("at") ? "NO DATA\r\r>" : answer;
            }
        };
        TestTask task = runOneCycle(elm);
        int fallback = elm.commands.indexOf("atcra7EC");
        assertTrue(fallback > 0);
        assertFalse(elm.commands.subList(fallback, elm.commands.size()).contains("atcra7XX"));
        //the first two requests are lost, the third is repeated with the other filter
        List<String> requests = elm.requests();
        assertEquals(requests.get(2), requests.get(3));
        assertValue(task, 139, 225);
        assertValue(task, 197, 48 * 64);
    }

    //a sleeping car must not end the use of the faster commands
    @Test
    public void keepsTheFasterCommandsIfTheCarSleeps() {
        final boolean[] asleep = {false};
        final TestElm sleeper = new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text).replace("v1.5", "v2.3");
                return asleep[0] && !text.startsWith("at") ? "NO DATA\r\r>" : answer;
            }
        };
        final int[] awake = {0};
        TestTask task = new TestTask(sleeper) {
            @Override
            boolean endOfCycle() {
                asleep[0] = true;
                for (String request : new String[]{"2101", "2103", "2104", "2161", "2166", "2107", "2180"}) {
                    getisoframe("79B", "7BB", request, 200, 2);
                }
                asleep[0] = false;
                awake[0] = sleeper.commands.size();
                getisoframe("79B", "7BB", "2101", 200, 2);
                getisoframe("79B", "7BB", "2101", 200, 2);
                return true;
            }
        };
        task.doInBackground();
        List<String> commands = sleeper.commands.subList(awake[0], sleeper.commands.size());
        assertTrue(commands.contains("atcra7XX"));
        assertFalse(commands.contains("atcra7BB"));
        assertTrue(commands.contains("0221018"));
    }

    @Test
    public void stopsUsingTheLineCountIfTheElmDoesNotKnowIt() {
        final int[] refused = {0};
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text);
                if (text.startsWith("at") || text.length() % 2 == 0) return answer;
                refused[0]++;
                return "?\r\r>";
            }
        };
        TestTask task = new TestTask(elm);
        task.speedInterval = 0L;
        task.doInBackground();

        assertEquals(5, refused[0]);
        assertValue(task, 223, 5000);
        assertValue(task, 197, 48 * 64);
    }

    //the document only gives the least length, this answer has one line more
    @Test
    public void takesTheLineCountFromTheAnswer() {
        final List<String> asked = new ArrayList<String>();
        final String[] again = {null};
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                if (!text.startsWith("022166")) return super.answer(text);
                asked.add(text);
                String[] lines = {"100E6166000C0159", "21007800E1000000", "2200FFFFFFFFFFFF"};
                int count = text.length() == 7 ? Character.digit(text.charAt(6), 16) : 3;
                StringBuilder answer = new StringBuilder();
                for (int i = 0; i < Math.min(3, count); i++) answer.append(lines[i]).append('\r');
                return answer + "\r>";
            }
        };
        TestTask task = new TestTask(elm) {
            @Override
            boolean endOfCycle() {
                again[0] = getisoframe("79B", "7BB", "2166", 200, 2);
                return true;
            }
        };
        task.doInBackground();
        assertValue(task, 139, 225);
        assertEquals(Arrays.asList("022166", "0221663"), asked);
        assertEquals(3, UdsResponse.completeLines(again[0], "2166"));
    }

    //the ELM327 may have lost them
    @Test
    public void repeatsTheSettingsAfterAFailure() {
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text);
                return text.equals("0322301C") ? "NO DATA\r\r>" : answer;
            }
        };
        runOneCycle(elm);
        int failed = elm.commands.indexOf("0322301C");
        assertEquals(Arrays.asList("atcra77E", "atsh75A", "0322301D"), elm.commands.subList(failed + 1, failed + 4));
    }

    @Test
    public void readsLessInHighSpeedMode() {
        assertEquals(FAST_REQUESTS, secondCycle(true, 10000L));
    }

    @Test
    public void readsTheWatchedCellsInHighSpeedMode() {
        List<String> expected = new ArrayList<String>(FAST_REQUESTS);
        expected.add("0221036");
        try {
            //every five seconds, or every second after a limit was passed
            CellAlarm.setWatching(true, false);
            assertEquals(FAST_REQUESTS, secondCycle(true, 1000L));
            CellAlarm.setWatching(true, true);
            assertEquals(expected, secondCycle(true, 1000L));
            assertFalse(CellAlarm.isWanted(false, false));
            CellAlarm.setWatching(true, false);
            assertFalse(CellAlarm.isWanted(true, false));
            assertTrue(CellAlarm.isWanted(true, true));
        }
        finally {
            CellAlarm.setWatching(false, false);
        }
    }

    @Test
    public void keepsReadingTheBatteryInHighSpeedModeWhileCharging() {
        List<String> expected = new ArrayList<String>(FAST_REQUESTS);
        expected.add("0221018");
        assertEquals(expected, secondCycle(true, 130000L));
    }


    //****************************************************************************************
    // Read-only
    //****************************************************************************************

    //only the services 21 and 22, which read data
    @Test
    public void neverWritesToTheCar() {
        TestElm elm = new TestElm();
        runOneCycle(elm);
        for (String command : elm.commands) {
            assertTrue(command, command.startsWith("at") || command.matches("(0221..|0322....)[1-9A-F]?"));
        }
    }

    @Test
    public void rejectsAllOtherServices() {
        TestElm elm = new TestElm();
        TestTask task = runOneCycle(elm); //connected now
        elm.commands.clear();

        for (String request : new String[]{"1003", "10C0", "1101", "14FFFFFF", "2701", "2EF190", "2E2050",
                "3001", "300101", "3101", "310101", "3B01", "3B8101", "3E00", "", "2101\r021003"}) {
            try {
                task.getisoframe("7E4", "7EC", request, 200, 1);
                fail(request);
            }
            catch (IllegalArgumentException expected) {
            }
            try {
                task.write(String.format("%02X", request.length() / 2) + request + "\r");
                fail(request);
            }
            catch (IllegalArgumentException expected) {
            }
        }
        assertTrue(elm.commands.isEmpty());
    }

    @Test
    public void allowsOnlySingleCommands() {
        assertTrue(BTELMAsyncTask.isAllowed("atsp6\r"));
        assertTrue(BTELMAsyncTask.isAllowed("022101\r"));
        assertTrue(BTELMAsyncTask.isAllowed("03222050\r"));
        assertTrue(BTELMAsyncTask.isAllowed("032220501\r"));
        assertTrue(BTELMAsyncTask.isAllowed("022142B\r"));
        for (String message : new String[]{"", "\r", "022101", "2101\r", "032101\r", "02222050\r",
                "atsp6\r021003\r", "at\r", "at sp6\r", "021003\r", "022101\r\r",
                "0210031\r", "032220500\r", "0322205011\r", "1\r"}) {
            assertFalse(message, BTELMAsyncTask.isAllowed(message));
        }
    }


    //****************************************************************************************
    // Values
    //****************************************************************************************

    @Test
    public void goesThroughTheStepsAndTurnsGreen() {
        TestTask task = runOneCycle(new TestElm());

        assertEquals(Arrays.asList(1, 2, 11, 12, 13, 14, 20, 21, 22, 23), task.values(0));
        assertEquals(Arrays.asList(0, 1, 2), task.values(1));
        assertEquals(Arrays.asList(2, 3), task.values(2));
        assertEquals(1, task.values(3).size());
        assertTrue(task.messages.contains("Connected to ELM327"));
    }

    @Test
    public void readsTheBroadcastFrames() {
        TestTask task = runOneCycle(new TestElm());

        assertValue(task, 178, 375);        //motor speed, 10 rpm
        assertValue(task, 106, 0);          //EVSE current
        assertValue(task, 187, 1);          //battery ok
        assertValue(task, 131, 155);        //available kWh x10
        assertValue(task, 132, 71);         //dashboard SOC
        assertValue(task, 133, 97);         //range
        assertValue(task, 134, 1023);       //not charging
        assertValue(task, 135, 160);        //kWh/100km x10
        assertValue(task, 185, 60);         //DC/DC load
    }

    @Test
    public void readsTheBattery() {
        TestTask task = runOneCycle(new TestElm());

        assertValue(task, 110, 2200);       //possible input and output power
        assertValue(task, 111, 6500);
        assertValue(task, 112, 37140);      //pack voltage x100
        assertValue(task, 113, 115778);     //current, mA
        assertValue(task, 114, 14250);      //12V battery
        assertValue(task, 115, 719626);     //SOC x10000
        assertValue(task, 116, 600000);     //Ah x10000
        assertValue(task, 123, 90);         //internal resistance
        assertValue(task, 125, 36);
        assertValue(task, 101, 21);         //temperatures
        assertValue(task, 102, 22);
        assertValue(task, 103, 23);
        assertValue(task, 104, 20);
        assertValue(task, 117, 20);
        assertValue(task, 140, 214);
        assertValue(task, 118, 170);        //health x2
        assertValue(task, 191, 1500);
        assertValue(task, 192, 1250);
        assertValue(task, 229, 45650);      //mileage
        assertValue(task, 120, 8200);       //kWh
        assertValue(task, 216, 8500);
        assertValue(task, 217, 8480);
        assertValue(task, 231, 3);
        assertValue(task, 126, 12);         //charge counters
        assertValue(task, 129, 345);
        assertValue(task, 130, 120);
        assertValue(task, 139, 225);
        assertValue(task, 136, 3873);       //highest and lowest cell
        assertValue(task, 137, 3823);
    }

    @Test
    public void readsAllCells() {
        TestTask task = runOneCycle(new TestElm());

        for (int i = 0; i < 96; i++) {
            assertValue(task, 501 + i, 3868 + (i * 7) % 11 - 5 - (i == 22 ? 40 : 0));
            //every third byte of the shunts is 5, each has the bits of four cells
            assertValue(task, 601 + i, (i / 4) % 3 == 0 && i % 2 == 1 ? 1 : 0);
        }
        assertNull(task.value(597));
        assertNull(task.value(697));
    }

    @Test
    public void readsTheVehicleAndTheInverter() {
        TestTask task = runOneCycle(new TestElm());

        assertValue(task, 225, 1);          //key
        assertValue(task, 223, 5000);       //speed x100
        assertValue(task, 226, 0);          //eco mode
        assertValue(task, 227, 1);          //kick down at 43 kW
        assertValue(task, 151, 75);         //heat water
        assertValue(task, 193, 0);          //insulation
        assertValue(task, 138, 5000);
        assertValue(task, 203, 48);         //heater
        assertValue(task, 198, 1);          //battery swaps, with the first battery
        assertValue(task, 165, 58);         //external temperature
        assertValue(task, 159, 7765008);    //used energy, Wh
        assertValue(task, 206, 16008);
        assertValue(task, 222, 1000505);    //trip, 0.0001 km

        assertValue(task, 119, 45678);      //odometer
        assertValue(task, 296, 45720);      //counter of the EVC
        assertValue(task, 199, 11885);      //voltage x32
        assertValue(task, 184, 25 * 64);
        assertValue(task, 160, 41 * 64);    //DC/DC, inverter, stator
        assertValue(task, 161, 45 * 64);
        assertValue(task, 197, 48 * 64);
        assertValue(task, 294, 1);
        assertValue(task, 167, 1852);       //current x16
    }

    @Test
    public void readsTheValuesWhileCharging() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            long elapsedMillis() {
                return 130000L;
            }
        });
        assertValue(task, 106, 16);
        //1.6667 km driven, 0.2667 kWh used and 0.0097 kWh charged: 70.81 %
        assertValue(task, 132, 70);
        assertValue(task, 134, 108);
        assertValue(task, 113, -9194);      //-3.5 kW at 380.7 V
        assertValue(task, 223, 0);
        assertValue(task, 225, 0);
        assertValue(task, 294, 0);
    }

    @Test
    public void readsTheTexts() {
        TestTask task = runTwoCycles(new TestElm());

        //in the order in which MainActivity shows the VIN
        assertEquals("SIMULATED00000001",
                text(task, 183, 1) + text(task, 182, 4) + text(task, 181, 4)
                        + text(task, 180, 4) + text(task, 179, 4));
        assertEquals("SIM00", text(task, 207, 4) + text(task, 208, 1));
        assertValue(task, 209, 1);
        assertEquals("SIM", text(task, 210, 3));
        assertEquals("00001", text(task, 211, 2) + text(task, 212, 3));
        assertValue(task, 213, 1);
        assertValue(task, 214, 2);
        assertValue(task, 215, 3);
    }

    private static String text(TestTask task, int indice, int length) {
        StringBuilder text = new StringBuilder();
        for (int i = length - 1; i >= 0; i--) text.append((char) (task.value(indice) >> (i * 8) & 255));
        return text.toString();
    }


    //****************************************************************************************
    // Errors
    //****************************************************************************************

    @Test
    public void acceptsNewerVersionsOfTheElm() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                return super.answer(text).replace("v1.5", "v2.3");
            }
        });
        assertTrue(task.messages.contains("Connected to ELM327"));
        assertValue(task, 223, 5000);

        for (String version : new String[]{"ELM327 v1.4", "ELM327 v1.4b", "ELM327 V2.0", "atws\u00a7ELM327 v2.3"}) {
            assertTrue(version, BTELMAsyncTask.isVersion(version, 1, 4));
        }
        for (String version : new String[]{"", "ELM327", "ELM327 v1.3a", "ELM327 v0.9"}) {
            assertFalse(version, BTELMAsyncTask.isVersion(version, 1, 4));
        }
    }

    @Test
    public void refusesAnOldVersionOfTheElm() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                return super.answer(text).replace("v1.5", "v1.3");
            }
        });
        assertTrue(task.messages.contains("ELM327 version 1.4 or newer needed!"));
        assertTrue(task.messages.contains("Incompatible ELM327, only 8/9 tests passed."));
        assertFalse(task.values(0).contains(21));
    }

    @Test
    public void givesUpIfTheElmDoesNotAnswer() throws IOException {
        TestElm elm = new TestElm() {
            @Override
            String answer(String text) {
                if (text.equals("ate0")) return super.answer(text);
                commands.add(text);
                return "";
            }
        };
        //without echo there is really nothing
        elm.connect();
        elm.getOutputStream().write("ate0\r".getBytes());
        while (elm.getInputStream().available() > 0) elm.getInputStream().read();
        elm.commands.clear();

        TestTask task = runOneCycle(elm);

        assertEquals(Arrays.asList("atws", "atz"), elm.commands);

        assertTrue(task.messages.contains("No response, check ELM327"));
        assertFalse(task.values(0).contains(21));
        assertEquals(Collections.singletonList(0), task.values(1));
    }

    //the frames with these ids do not come
    private static TestElm withoutFrames(final String... ids) {
        return new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text);
                for (String id : ids) if (text.equals("atcra" + id)) super.answer("atcra000");
                return answer;
            }
        };
    }

    @Test
    public void staysYellowAndSendsNoRequestsWithoutCanActivity() {
        TestElm elm = withoutFrames("1F8", "42E");
        TestTask task = new TestTask(elm);
        task.askSilentCar = false;
        task.doInBackground();

        assertEquals(Arrays.asList(0, 1), task.values(1));
        assertNull(task.value(178));
        assertTrue(elm.requests().isEmpty());
        assertTrue(task.values(3).isEmpty());
    }

    @Test
    public void takesFrame42eForCanActivityWithout1f8() {
        TestElm elm = withoutFrames("1F8");
        TestTask task = runOneCycle(elm);

        assertEquals(Arrays.asList(0, 1, 2), task.values(1));
        assertNull(task.value(178));
        assertEquals(Collections.singletonList(1), task.values(187)); //read only once
        assertValue(task, 223, 5000);
        assertEquals(1, task.values(3).size());
    }

    @Test
    public void ignoresRequestsWithoutAnswer() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                if (text.equals("0322302C")) return "NO DATA\r\r>";
                return super.answer(text);
            }
        });
        assertNull(task.value(197));
        assertValue(task, 160, 41 * 64); //the next one is fine
    }

    @Test
    public void ignoresTheRefusalOfARequest() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                if (text.equals("03223018")) return "037F2231AAAAAAAA\r\r>";
                //refused although several lines are expected
                if (text.equals("022101")) return "037F2131AAAAAAAA\r\r>";
                return super.answer(text);
            }
        });
        assertNull(task.value(160));
        assertNull(task.value(113));
        assertValue(task, 161, 45 * 64); //the next ones are fine
        assertValue(task, 119, 45678);
    }

    @Test
    public void ignoresADamagedAnswer() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                String answer = super.answer(text);
                if (!text.equals("022101")) return answer;
                //one digit in the middle of the second line
                return answer.substring(0, 17 + 8) + "?" + answer.substring(17 + 9);
            }
        });
        assertNull(task.value(113));
        assertNull(task.value(112));
        assertValue(task, 119, 45678);
    }

    @Test
    public void readsAnswersThatAreLongerThanExpected() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                if (!text.equals("022166")) return super.answer(text);
                return "10186166000C0159\r21007800E1111111\r2211111111111111\r2311111111AAAAAA\r\r>";
            }
        });
        assertValue(task, 139, 225);
        assertValue(task, 501, 3863); //2141 is the next request
    }

    //no prompt: the request is given up, the others go on
    @Test(timeout = 20000)
    public void goesOnIfAnAnswerIsNotComplete() {
        TestTask task = runOneCycle(new TestElm() {
            @Override
            String answer(String text) {
                if (text.equals("022104")) return "101061041111";
                return super.answer(text);
            }
        });
        assertNull(task.value(101));
        assertValue(task, 118, 170);
        assertValue(task, 197, 48 * 64);
    }


    //****************************************************************************************
    // Cancel
    //****************************************************************************************

    @Test
    public void cancelAbortsABlockedConnect() throws Exception {

        final CountDownLatch connecting = new CountDownLatch(1);
        final CountDownLatch closed = new CountDownLatch(1);
        final CountDownLatch ended = new CountDownLatch(1);

        //like Bluetooth: ignores the interrupt, only close() helps
        TestElm elm = new TestElm() {
            @Override
            public void connect() throws IOException {
                connecting.countDown();
                while (true) {
                    try {
                        closed.await();
                        throw new IOException("Closed");
                    }
                    catch (InterruptedException ignored) {
                    }
                }
            }

            @Override
            public synchronized void close() {
                closed.countDown();
            }
        };

        TestTask task = new TestTask(elm) {
            @Override
            Void doInBackground() {
                super.doInBackground();
                ended.countDown();
                return null;
            }
        };
        task.start();
        assertTrue(connecting.await(5, TimeUnit.SECONDS));

        task.cancel();

        assertTrue(ended.await(5, TimeUnit.SECONDS));
        assertTrue(elm.commands.isEmpty());
    }

    //with WLAN there is no broadcast about a lost connection
    @Test
    public void connectsAgainAfterTheLossOfWlan() {
        final List<TestElm> transports = new ArrayList<TestElm>();
        TestTask task = new TestTask(null) {
            @Override
            ElmTransport createTransport() {
                final boolean first = transports.isEmpty();
                TestElm elm = new TestElm() {
                    @Override
                    String answer(String text) {
                        if (first && commands.size() == 30) close();
                        return super.answer(text);
                    }
                };
                transports.add(elm);
                return elm;
            }

            @Override
            boolean endOfCycle() {
                return transports.size() > 1;
            }
        };
        task.simulation = false;
        task.wlan = true;
        task.doInBackground();

        assertEquals(2, transports.size());
        assertEquals("atws", transports.get(1).commands.get(0));
        assertEquals(2, Collections.frequency(task.messages, "Connected to ELM327"));
        //and goes on reading
        assertTrue(transports.get(1).commands.contains("atma"));
    }

    //the same commands and values as without the network in between
    @Test
    public void readsEverythingOverWlan() throws IOException {
        TestElm direct = new TestElm();
        TestTask expected = runOneCycle(direct);

        final TestElm elm = new TestElm();
        ElmServer server = new ElmServer(0) {
            @Override
            ElmTransport createElm() {
                return elm;
            }
        };
        try {
            TestTask task = new TestTask(new WlanElmTransport(null, "127.0.0.1", server.port()));
            task.simulation = false;
            task.wlan = true;
            task.doInBackground();

            assertEquals(direct.commands, elm.commands);
            for (int i = KangooSignals.EVENT_OFFSET; i < 700; i++) {
                assertEquals("index " + i, expected.value(i), task.value(i));
            }
            assertEquals(1, server.connections);
        }
        finally {
            server.close();
        }
    }

    //the adapter is switched off and on while the app reads
    @Test
    public void connectsAgainOverWlan() throws IOException {
        final ElmServer server = new ElmServer(0) {
            @Override
            ElmTransport createElm() {
                return new TestElm();
            }
        };
        try {
            TestTask task = new TestTask(null) {
                @Override
                ElmTransport createTransport() {
                    return new WlanElmTransport(null, "127.0.0.1", server.port());
                }

                @Override
                boolean endOfCycle() {
                    if (server.connections >= 3) return true;
                    try {
                        server.drop();
                    }
                    catch (IOException e) {
                        throw new AssertionError(e);
                    }
                    return false;
                }
            };
            task.simulation = false;
            task.wlan = true;
            task.doInBackground();

            assertEquals(3, server.connections);
            assertEquals(3, Collections.frequency(task.messages, "Connected to ELM327"));
            assertValue(task, 119, 45678);
        }
        finally {
            server.close();
        }
    }

    //the version and the broadcast frames come later than with Bluetooth
    @Test
    public void waitsForLateLinesOverWlan() throws IOException {
        final TestElm elm = new TestElm();
        ElmServer server = new ElmServer(0) {
            @Override
            ElmTransport createElm() {
                return elm;
            }
        };
        server.lateLines = 45;
        server.lateMillis = 250;
        try {
            TestTask task = new TestTask(new WlanElmTransport(null, "127.0.0.1", server.port()));
            task.simulation = false;
            task.wlan = true;
            task.doInBackground();

            assertEquals(0, server.lateLines);
            assertTrue(task.messages.toString(), task.messages.contains("Connected to ELM327"));
            assertFalse(elm.commands.contains("atz"));
            assertValue(task, 1, 2);            //green, so the first frame was read
            assertValue(task, 133, 97);
            assertValue(task, 119, 45678);
        }
        finally {
            server.close();
        }
    }


    //the smallest packets, and an interval as after a slow connection
    @Test
    public void readsEverythingOverBluetoothLe() {
        TestElm direct = new TestElm();
        TestTask expected = runOneCycle(direct);

        TestElm elm = new TestElm();
        FakeBleLink link = new FakeBleLink(elm, 20, 10);
        TestTask task = new TestTask(new BleElmTransport(link));
        task.ble = true;
        task.doInBackground();

        assertEquals(direct.commands, elm.commands);
        for (int i = KangooSignals.EVENT_OFFSET; i < 700; i++) {
            assertEquals("index " + i, expected.value(i), task.value(i));
        }
        assertEquals(20, link.longestReceived);
    }

    //trying again would lock some adapters
    @Test
    public void endsIfTheAdapterIsNotPaired() {
        final int[] attempts = {0};
        TestTask task = new TestTask(new TestElm() {
            @Override
            public void connect() throws IOException {
                attempts[0]++;
                throw new BlePairingException("The adapter is not paired");
            }
        });
        task.doInBackground();
        assertEquals(1, attempts[0]);
    }


    //****************************************************************************************
    // A car without the frames 1F8 and 42E
    //****************************************************************************************

    static class CarWithoutFrames extends TestElm {

        boolean asleep = false;
        final List<String> missing = new ArrayList<String>(Arrays.asList("1F8", "42E"));

        @Override
        String broadcastFrame(String id) {
            return asleep || missing.contains(id) ? null : super.broadcastFrame(id);
        }
    }

    @Test
    public void readsAllValuesOfACarWithoutTheUsualFrames() {
        CarWithoutFrames car = new CarWithoutFrames();
        TestTask task = runTwoCycles(car);
        assertEquals(Integer.valueOf(2), task.value(1));
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            assertTrue(request.data, count(car.requests(), request.data) > 0);
        }
        assertValue(task, 223, 5000);
    }

    //a request could wake it up
    @Test
    public void asksNothingIfTheBusIsSilent() {
        CarWithoutFrames car = new CarWithoutFrames();
        car.asleep = true;
        TestTask task = runOneCycle(car);
        assertEquals(Integer.valueOf(1), task.value(1));
        assertTrue(car.requests().isEmpty());
        assertTrue(car.commands.contains("atcf000"));
    }

    @Test
    public void asksNothingWithoutTheFramesIfItIsSwitchedOff() {
        CarWithoutFrames car = new CarWithoutFrames();
        TestTask task = new TestTask(car);
        task.askSilentCar = false;
        task.doInBackground();
        assertTrue(car.requests().isEmpty());
        assertFalse(car.commands.contains("atcf000"));
    }

    //the app may be connected before the key is switched on, all values must not wait for the next minute then
    @Test
    public void readsAllValuesWhenTheCarWakesUp() {
        final CarWithoutFrames car = new CarWithoutFrames();
        car.missing.clear();
        car.asleep = true;
        final boolean[] silent = {false};
        TestTask task = new TestTask(car) {
            private int passes = 0;

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                //two passes with the car awake
                if (indice == 0 && dado == 21 && !car.asleep && ++passes > 2) stop = true;
            }

            @Override
            boolean endOfCycle() {
                if (car.asleep) silent[0] = car.requests().isEmpty();
                car.asleep = false;
                return false;
            }
        };
        task.doInBackground();
        assertTrue(silent[0]);
        assertEquals(Integer.valueOf(2), task.value(1));
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            assertTrue(request.data, count(car.requests(), request.data) > 0);
        }
    }

    //a car that sends 1F8 sleeps when it stops, it must not be kept awake
    @Test
    public void doesNotAskACarThatStoppedSendingItsFrames() {
        final CarWithoutFrames car = new CarWithoutFrames();
        car.missing.clear();
        final int[] cycle = {0};
        TestTask task = new TestTask(car) {
            @Override
            boolean endOfCycle() {
                if (++cycle[0] == 1) car.missing.addAll(Arrays.asList("1F8", "42E"));
                if (cycle[0] == 2) car.commands.clear();
                return cycle[0] == 4;
            }
        };
        task.doInBackground();
        assertEquals(Integer.valueOf(1), task.value(1));
        assertTrue(car.requests().isEmpty());
        assertFalse(car.commands.contains("atcf000"));
    }

    @Test
    public void stopsAskingWhenACarWithoutTheUsualFramesFallsAsleep() {
        final CarWithoutFrames car = new CarWithoutFrames();
        TestTask task = new TestTask(car) {
            @Override
            boolean endOfCycle() {
                car.asleep = true;
                return value(1) == 1;
            }
        };
        task.doInBackground();
        assertEquals(Integer.valueOf(1), task.value(1));
    }

    //****************************************************************************************
    // Lost answers of what is hardly ever read
    //****************************************************************************************

    //an answer replaces the one of the car the first times a request is sent
    private static TestElm withAnswer(final String request, final String replacement, final int times) {
        return new TestElm() {
            private int left = times;

            @Override
            String answer(String text) {
                String answer = super.answer(text);
                return text.startsWith(request) && left-- > 0 ? replacement : answer;
            }
        };
    }

    private static int journalValues(TestTask task) {
        int count = 0;
        for (int[] event : task.events) {
            int position = event[0] - KangooSignals.EVENT_JOURNAL;
            if (position >= 0 && position < Journal.FIRST_REFUSAL && event[1] != KangooValues.UNKNOWN) count++;
        }
        return count;
    }

    //lists of before and after a charge must never be mixed
    @Test
    public void showsTheJournalOnlyIfItIsComplete() {
        //a lost request is repeated, so more than one answer has to be missing
        List<List<String>> passes = new ArrayList<List<String>>();
        TestTask task = runPasses(withAnswer("032233D7", "NO DATA\r\r>", 1000), passes, 8);
        assertEquals(0, journalValues(task));
        //it does not ask all the time
        int tried = 0;
        for (List<String> pass : passes) if (count(pass, "2233D4") > 0) tried++;
        assertEquals(3, tried);
        for (List<String> pass : passes) assertEquals(0, count(pass, "2233D8"));
    }

    @Test
    public void readsTheJournalAgainAfterALostAnswer() {
        //enough to lose the first attempt with all its repetitions
        List<List<String>> passes = new ArrayList<List<String>>();
        TestElm failing = withAnswer("032233D7", "NO DATA\r\r>", 1000);
        runPasses(failing, passes, 2);
        int repetitions = count(passes.get(1), "2233D7");
        assertTrue(repetitions > 0);

        passes.clear();
        TestTask task = runPasses(withAnswer("032233D7", "NO DATA\r\r>", repetitions), passes, 4);
        assertEquals(Journal.FIRST_REFUSAL, journalValues(task));
        assertEquals(0, count(passes.get(1), "2233D8"));
        assertEquals(1, count(passes.get(2), "2233D8"));
        assertEquals(0, count(passes.get(3), "2233D4"));
    }

    //a car that does not know one of the lists still has the others
    @Test
    public void refusedListOfTheJournalStaysUnknown() {
        List<List<String>> passes = new ArrayList<List<String>>();
        TestTask task = runPasses(withAnswer("032233D7", "037F2231AAAAAAAA\r\r>", 1000), passes, 3);
        assertEquals(Journal.FIRST_REFUSAL - Journal.CHARGES, journalValues(task));
        assertEquals(0, count(passes.get(2), "2233D4"));
    }
}
