package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Decodes one response for each request and broadcast frame of docs/signals-kangoo.md. The responses
 * and the expected values are computed by hand from the document. Bytes without a signal are 11,
 * the padding is AA.
 */
public class KangooSignalsTest {

    private static final Map<String, String> SAMPLES = new TreeMap<String, String>();
    private static final Map<String, Map<Integer, Integer>> EXPECTED = new TreeMap<String, Map<Integer, Integer>>();

    //pairs of event (index + 100) and value
    private static void sample(String request, String frames, int... eventsAndValues) {
        Map<Integer, Integer> values = new TreeMap<Integer, Integer>();
        for (int i = 0; i < eventsAndValues.length; i += 2) values.put(eventsAndValues[i], eventsAndValues[i + 1]);
        SAMPLES.put(request, frames);
        EXPECTED.put(request, values);
    }

    static {
        //LBC
        sample("2101", "1035610111111111" + "211111FFFFCF2C11" + "2211111111111111" + "2311111111089819"
                        + "2464947037AA1111" + "25005A1111000AFC" + "2680000927C01111" + "270024111111AAAA",
                113, 12500,         //-12.5 A, the sign is inverted
                110, 2200, 111, 6500, 112, 38000, 114, 14250, 123, 90,
                115, 720000,        //72 %
                116, 600000,        //60 Ah
                125, 36);
        sample("2103", "1023610311111111" + "21FFD8111111110F" + "228C0F3C11111111" + "2311111111111111"
                        + "2411111111111111" + "2511AAAAAAAAAAAA",
                140, -40, 136, 3980, 137, 3900);
        sample("2104", "1010610411111511" + "2111161111171111" + "22FBFA11AAAAAAAA",
                101, 21, 102, 22, 103, 23, 104, -5, 117, -6);
        sample("2161", "1018616104E205DC" + "2111111111AA0000" + "22B2520000200821" + "23342120BFAAAAAA",
                192, 1250, 191, 1500, 118, 170, 229, 45650, 120, 8200, 216, 8500, 217, 8480,
                231, 2);            //KCAPM done, KCAPL not
        sample("2166", "100A6166000C0159" + "21007800E1AAAAAA", 126, 12, 129, 345, 130, 120, 139, 225);
        sample("2180", "101A618032333736" + "214B054145534831" + "2230323312340007" + "23ABCD11111111AA",
                207, 0x32333736, 208, 0x4B, 209, 5, 210, 0x414553, 211, 0x4831, 212, 0x303233,
                213, 4660, 214, 7, 215, 43981);

        //EVC
        sample("22200E", "0462200E01AAAAAA", 225, 1);
        sample("222050", "056220501388AAAA", 223, 5000);
        sample("222C2C", "04622C2C01AAAAAA", 227, 1);
        sample("22202E", "0562202E026CAAAA", 233, 620);
        sample("22200F", "0462200FF4AAAAAA", 234, 4);
        sample("223452", "04623452FFAAAAAA", 226, 1);
        sample("22204C", "0462204CFCAAAAAA", 230, 4);
        sample("222035", "046220355AAAAAAA", 228, 90);
        sample("22332C", "0462332CF9AAAAAA", 232, 1);
        sample("223307", "046233074BAAAAAA", 151, 75);
        sample("22330C", "0462330CFEAAAAAA", 193, 2);
        sample("223347", "0462334730AAAAAA", 203, 48);
        sample("22336C", "0562336C0003AAAA", 198, 3);
        sample("2233B1", "046233B13AAAAAAA", 165, 58);
        sample("2233DC", "066233DC767C28AA", 159, 7765032);
        sample("2233DD", "066233DD003E80AA", 206, 16000);
        sample("2233DE", "076233DE000F4240", 222, 1000000);
        sample("2233EE", "056233EE1388AAAA", 138, 5000);
        //VF1FW0ZEC12345678
        sample("2181", "1015618156463146" + "2157305A45433132" + "2233343536373811" + "2311AAAAAAAAAAAA",
                183, 'V', 182, 0x46314657, 181, 0x305A4543, 180, 0x31323334, 179, 0x35363738);

        //journal: the ten values of a list, then the reasons with bits that have no meaning
        sample("223375", "1008623375F8F900" + "210C04AAAAAAAAAA", 811, 0, 812, 1, 813, 0, 814, 4, 815, 4);
        journal("2233D4", 3, 0, 0);
        journal("2233D5", 1, 1, 0xFC);
        journal("2233D6", 1, 2, 0xFC);
        journal("2233D7", 2, 3, 0);
        journal("2233D8", 1, 4, 0);
        journal("2233D9", 2, 5, 0);
        journal("223411", 3, 6, 0);
        journal("223412", 2, 7, 0);
        journal("223413", 2, 8, 0);
        journal("223414", 2, 9, 0);
        journal("223416", 2, 10, 0);

        sample("222006", "0662200600B298AA", 296, 45720);

        //TDB
        sample("2118", "05611800B26EAAAA", 119, 45678);
        sample("2119", "0461192EE0AAAAAA", 235, 12000);
        sample("211A", "03611A07AAAAAAAA", 236, 7);

        //PEB
        sample("22300E", "0562300E2F80AAAA", 199, 12160);
        sample("223013", "056230130640AAAA", 184, 1600);
        sample("223018", "056230180A40AAAA", 160, 2624);
        sample("22301C", "0462301CFEAAAAAA", 294, 0);
        sample("22301D", "0562301DFF38AAAA", 167, -200);
        sample("22302B", "0562302BFD80AAAA", 161, -640);    //-10 degC
        sample("22302C", "0562302C0C00AAAA", 197, 3072);

        //cells: 3840 mV and one more for each cell
        sample("2141", cellFrames("2141", 126, 0, 62), cellValues(0, 62));
        sample("2142", cellFrames("2142", 74, 62, 34), cellValues(62, 34));

        //cells 0, 5, 10, 15 and the last four. The high half of the first byte has no meaning.
        int[] shunts = new int[192];
        List<Integer> active = Arrays.asList(601, 606, 611, 616, 693, 694, 695, 696);
        for (int i = 0; i < 96; i++) {
            shunts[2 * i] = 601 + i;
            shunts[2 * i + 1] = active.contains(601 + i) ? 1 : 0;
        }
        sample("2107", "101A6107F8040201" + "2100000000000000" + "2200000000000000" + "2300000000000FAA", shunts);
    }

    //0 to 3, 0 to 3, ... The unused bits are set.
    private static void journal(String request, int bytes, int list, int unused) {
        StringBuilder data = new StringBuilder("62" + request.substring(2));
        int[] expected = new int[20];
        for (int i = 0; i < 10; i++) {
            data.append(String.format(Locale.US, "%0" + 2 * bytes + "X", i % 4 | unused));
            expected[2 * i] = 701 + 10 * list + i;
            expected[2 * i + 1] = i % 4;
        }
        sample(request, frames(data, 3 + 10 * bytes), expected);
    }

    private static int[] cellValues(int first, int count) {
        int[] values = new int[2 * count];
        for (int i = 0; i < count; i++) {
            values[2 * i] = 501 + first + i;
            values[2 * i + 1] = 3840 + first + i;
        }
        return values;
    }

    private static String cellFrames(String request, int length, int first, int count) {
        StringBuilder data = new StringBuilder("61" + request.substring(2));
        for (int i = 0; i < count; i++) data.append(String.format(Locale.US, "0F%02X", first + i));
        while (data.length() < 2 * length) data.append("11");
        return frames(data, length);
    }

    private static String frames(StringBuilder data, int length) {
        while ((data.length() - 12) % 14 != 0) data.append("AA");
        StringBuilder frames = new StringBuilder(String.format(Locale.US, "10%02X", length));
        frames.append(data.substring(0, 12));
        for (int i = 12, sequence = 1; i < data.length(); i += 14, sequence++) {
            frames.append(String.format(Locale.US, "2%X", sequence % 16)).append(data.substring(i, i + 14));
        }
        return frames.toString();
    }

    private static KangooSignals.Request request(String data) {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) if (request.data.equals(data)) return request;
        throw new AssertionError("Not in the table: " + data);
    }

    private static class Values extends TreeMap<Integer, Integer> implements KangooSignals.Publisher {
        @Override
        public void publish(int event, int value) {
            assertFalse("published twice: " + event, containsKey(event));
            put(event, value);
        }
    }

    @Test
    public void decodesEveryRequest() {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            assertNotNull("no sample for " + request.data, SAMPLES.get(request.data));
            Values values = new Values();
            assertTrue(request.data, request.decode(SAMPLES.get(request.data), values));
            assertEquals(request.data, EXPECTED.get(request.data), values);
        }
        assertEquals(SAMPLES.size(), KangooSignals.REQUESTS.size());
    }

    @Test
    public void decodesTheOtherValueOfTheFlags() {
        Values values = new Values();
        request("22200E").decode("0462200EFEAAAAAA", values);
        request("22301C").decode("0462301C01AAAAAA", values);
        assertEquals("{225=0, 294=1}", values.toString());
    }

    @Test
    public void publishesNothingWithoutAValidResponse() {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            Values values = new Values();
            String service = request.data.substring(0, 2);
            assertFalse(request.decode(null, values));
            assertFalse(request.decode("NO DATA", values));
            assertFalse(request.decode("037F" + service + "31AAAAAAAA", values));
            String sample = SAMPLES.get(request.data);
            assertFalse(request.decode(sample.substring(0, sample.length() - 16), values));
            assertTrue(values.isEmpty());
        }
    }

    //ECU, minimum length, frames and how often, in the order of sending
    @Test
    public void hasTheRequestsOfTheDocument() {
        List<String> table = new ArrayList<String>();
        for (KangooSignals.Request r : KangooSignals.REQUESTS) {
            table.add(r.ecu + " " + r.data + " " + r.minLength + " " + r.minFrames() + " " + r.cycle);
        }
        assertEquals(Arrays.asList(
                "EVC 222050 5 1 ALWAYS", "EVC 222C2C 4 1 ALWAYS", "EVC 22202E 5 1 ALWAYS",
                "EVC 22200F 4 1 ALWAYS",
                "PEB 22301C 4 1 ALWAYS", "PEB 22301D 5 1 ALWAYS",
                "PEB 22300E 5 1 ALWAYS",
                "EVC 22200E 4 1 SECOND", "EVC 223452 4 1 SECOND",
                "EVC 22204C 4 1 SECOND", "EVC 222035 4 1 SECOND",
                "LBC 2101 53 8 SECOND", "LBC 2103 35 6 SECOND",
                "EVC 22332C 4 1 FIVE_SECONDS",
                "EVC 2233DC 6 1 TEN_SECONDS", "EVC 2233DD 6 1 TEN_SECONDS",
                "EVC 2233DE 7 1 TEN_SECONDS", "EVC 223347 4 1 TEN_SECONDS",
                "PEB 223013 5 1 TEN_SECONDS", "EVC 22336C 5 1 TEN_SECONDS", "TDB 2118 5 1 TEN_SECONDS",
                "EVC 222006 6 1 MINUTE",
                "LBC 2104 16 3 MINUTE", "LBC 2161 24 4 MINUTE", "LBC 2166 10 2 MINUTE",
                "LBC 2141 126 19 MINUTE", "LBC 2142 74 11 MINUTE", "LBC 2107 26 4 MINUTE",
                "LBC 2180 26 4 MINUTE", "EVC 2181 21 4 MINUTE", "EVC 223307 4 1 MINUTE",
                "EVC 22330C 4 1 MINUTE", "EVC 2233B1 4 1 MINUTE", "EVC 2233EE 5 1 MINUTE",
                "EVC 223375 8 2 MINUTE",
                "EVC 2233D4 33 5 TEN_MINUTES", "EVC 2233D5 13 2 TEN_MINUTES", "EVC 2233D6 13 2 TEN_MINUTES",
                "EVC 2233D7 23 4 TEN_MINUTES", "EVC 2233D8 13 2 TEN_MINUTES", "EVC 2233D9 23 4 TEN_MINUTES",
                "EVC 223411 33 5 TEN_MINUTES", "EVC 223412 23 4 TEN_MINUTES", "EVC 223413 23 4 TEN_MINUTES",
                "EVC 223414 23 4 TEN_MINUTES", "EVC 223416 23 4 TEN_MINUTES",
                "TDB 2119 4 1 TEN_MINUTES", "TDB 211A 3 1 TEN_MINUTES",
                "PEB 223018 5 1 MINUTE", "PEB 22302B 5 1 MINUTE", "PEB 22302C 5 1 MINUTE"), table);
    }

    //their answers are only logged
    @Test
    public void loggedOnlyRequestsReadWithoutSignals() {
        for (KangooSignals.Request request : KangooSignals.LOGGED_ONLY) {
            assertTrue(request.data, UdsResponse.isReadRequest(request.data));
            assertTrue(request.data, request.signals.isEmpty());
        }
    }

    //otherwise a valid response could make the decoder throw
    @Test
    public void allSignalsAreWithinTheMinimumLength() {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            assertTrue(request.data, UdsResponse.isReadRequest(request.data));
            for (KangooSignals.Signal signal : request.signals) {
                int lastBit = (signal.firstByte - 1) * 8 + signal.bitOffset + signal.bitCount;
                assertTrue(request.data + " " + signal.event, lastBit <= request.minLength * 8);
            }
        }
    }

    //one source for each index, all inside of the array and not on the places that MainActivity uses
    @Test
    public void usesEachIndexOnce() {
        Set<Integer> events = new HashSet<Integer>();
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            for (KangooSignals.Signal signal : request.signals) assertTrue(events.add(signal.event));
        }
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            for (KangooSignals.FrameSignal signal : frame.signals) assertTrue(events.add(signal.index + 100));
        }
        for (int event : events) {
            assertTrue("event " + event, event >= 101 && event <= 299 && event != KangooSignals.Index.RANGE_DISPLAY + 100 || event >= 501 && event <= 596
                    || event >= 601 && event <= 696 || event >= 701 && event <= 815);
        }
    }


    //****************************************************************************************
    // Broadcast frames
    //****************************************************************************************

    private static String decode(KangooSignals.Frame frame, String line) {
        final Values values = new Values();
        new BTELMAsyncTask(null, null) {
            @Override
            void publishProgress(int indice, int dado) {
                values.publish(indice, dado);
            }
        }.publishFrame(frame, line);
        return values.toString();
    }

    @Test
    public void decodesEveryBroadcastFrame() {
        assertEquals("{178=375}", decode(KangooSignals.MOTOR, "FFFFFFFFFF2EFFFF"));
        assertEquals("{106=16, 187=2}", decode(KangooSignals.CHARGER, "00002000010F0000"));
        assertEquals("{131=155}", decode(KangooSignals.ENERGY, "00000000000026C0"));
        assertEquals("{132=71, 133=97, 134=104, 135=160}", decode(KangooSignals.DASHBOARD, "000000C71A061280"));
        assertEquals("{185=60}", decode(KangooSignals.DCDC, "3CFFFFFFFFFFFFFF"));
        assertEquals(5, KangooSignals.FRAMES.size());
    }

    @Test
    public void doesNotPublishInvalidValues() {
        assertEquals("{}", decode(KangooSignals.ENERGY, "0000000000000000"));
        assertEquals("{131=300}", decode(KangooSignals.ENERGY, "0000000000004B00"));
        assertEquals("{}", decode(KangooSignals.ENERGY, "0000000000004B40"));       //301
        assertEquals("{134=1023}", decode(KangooSignals.DASHBOARD, "0000007FFFFFFFFC"));
        //SOC 126, 901 minutes, 1022 km, 90.0 kWh/100 km
        assertEquals("{132=126, 133=1022, 134=901}", decode(KangooSignals.DASHBOARD, "0000007EE17FEE10"));
        assertEquals("{}", decode(KangooSignals.DCDC, "FF00000000000000"));
        assertEquals("{185=254}", decode(KangooSignals.DCDC, "FE00000000000000"));
    }

    @Test
    public void hasTheFramesOfTheDocument() {
        List<String> table = new ArrayList<String>();
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) table.add(frame.id + " " + frame.cycle);
        assertEquals(Arrays.asList("1F8 ALWAYS", "42E TEN_SECONDS", "427 FIVE_SECONDS",
                "654 FIVE_SECONDS", "1FD FIVE_SECONDS"), table);
    }

    @Test
    public void chargesBetween1And900Minutes() {
        assertFalse(KangooSignals.isCharging(0));
        assertTrue(KangooSignals.isCharging(1));
        assertTrue(KangooSignals.isCharging(900));
        assertFalse(KangooSignals.isCharging(901));
        assertFalse(KangooSignals.isCharging(Integer.MAX_VALUE));
    }
}
