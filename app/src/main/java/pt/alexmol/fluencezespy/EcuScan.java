package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Looks for the ECUs of the car, to see how a car differs from the one that the app was made with. Only
 * reachable in debug builds, see ConnectionSettings.
 *
 * It listens to the broadcast frames, asks the functional address 7DF, then each known address for its
 * identification, and finally reads once all that the app reads from the ECUs that answered. Like
 * everything else it only uses the services 21 and 22.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class EcuScan {

    private static final Pattern VERSION = Pattern.compile("ELM327 v\\d{1,3}\\.\\d{1,3}[a-z]?", Pattern.CASE_INSENSITIVE);
    private static final Pattern VOLTAGE = Pattern.compile("(\\d{1,2}\\.\\d)\\d?V", Pattern.CASE_INSENSITIVE);
    //with the header: 11 bit id and up to 8 bytes
    private static final Pattern FRAME = Pattern.compile("([0-7][0-9A-F]{2})(?:[0-9A-F]{2}){1,8}");

    private static final String IDENTIFICATION = "2180";
    private static final long ANSWER_TIMEOUT = 2500L;
    private static final int LISTEN_MILLIS = 1500;
    //a busy bus soon fills the buffer of the ELM327, which then stops
    private static final int MAX_LISTEN_STARTS = 30;
    private static final int MAX_UNANSWERED = 3;

    static final class Address {
        final String name;
        final String request;
        final String response;
        final String data;          //what it is asked for

        private Address(String name, String request, String response, String data) {
            this.name = name;
            this.request = request;
            this.response = response;
            this.data = data;
        }

        //29 bit instead of 11 bit
        boolean isExtended() {
            return request.length() > 3;
        }
    }

    private static Address address(String name, String request, String response) {
        return new Address(name, request, response, IDENTIFICATION);
    }

    //All ECUs of the X61, phase 1 and 2, that are on the CAN bus of the diagnostic connector. Those of the
    //multimedia bus and those with K-Line can not be reached. Source: see docs/signals-kangoo.md
    static final List<Address> ADDRESSES = Collections.unmodifiableList(Arrays.asList(
            address("LBC", "79B", "7BB"),
            address("EVC", "7E4", "7EC"),
            address("PEB", "75A", "77E"),
            address("LBC2", "796", "7B6"),
            address("BCB", "792", "793"),
            address("VCCU", "719", "739"),
            address("BCM", "745", "765"),
            address("USM", "74D", "76D"),
            address("Meter cluster", "743", "763"),
            address("ABS", "740", "760"),
            address("EPS", "742", "762"),
            address("HVAC", "744", "764"),
            address("Airbag", "752", "772"),
            address("TPMS", "758", "778"),
            address("Parking sonar", "74E", "76E"),
            address("DCM", "7CA", "7DA"),
            address("C-Box", "780", "7A0"),
            address("Sliding door left", "759", "779"),
            address("Sliding door right", "709", "729"),
            address("ECM", "7E0", "7E8"),
            address("Transmission", "7E1", "7E9"),
            //battery controller of another car, asked for a value that one is known to answer
            new Address("29-bit battery", "18DADBF1", "18DAF1DB", "229005")));

    enum State { SILENT, REFUSED, ANSWERED }

    static final class Answer {
        final Address address;
        final State state;
        final String part;          //part number, null if unknown
        int valuesAsked = 0;        //requests for what the pages show
        int valuesRead = 0;

        private Answer(Address address, State state, String part) {
            this.address = address;
            this.state = state;
            this.part = part;
        }
    }

    interface Progress {
        void onProgress(int done, int total);
    }

    //null if the device did not answer like an ELM327
    String version = null;
    //in V, null if unknown
    String voltage = null;
    final List<Answer> answers = new ArrayList<Answer>();
    //ids of the ECUs that answered to 7DF, null if the ELM327 does not know a command for it
    Set<String> functional = null;
    //ids of all frames that were received
    final Set<String> frames = new TreeSet<String>();

    private final ElmTransport transport;
    private final Progress progress;
    private InputStream in;
    private OutputStream out;
    private int unanswered = 0;

    private EcuScan(ElmTransport transport, Progress progress) {
        this.transport = transport;
        this.progress = progress;
    }

    //see step 20 of BTELMAsyncTask
    boolean isSupported() {
        return version != null && BTELMAsyncTask.isVersion(version, 1, 4);
    }

    int answered() {
        int count = 0;
        for (Answer answer : answers) if (answer.state != State.SILENT) count++;
        return count;
    }

    //Connects and closes the transport again. Blocks, another thread can abort it with transport.close().
    static EcuScan run(ElmTransport transport, Progress progress) throws IOException {
        EcuScan scan = new EcuScan(transport, progress);
        try {
            transport.connect();
            scan.in = transport.getInputStream();
            scan.out = transport.getOutputStream();
            scan.setUp();
            if (scan.isSupported()) {
                scan.listen();
                scan.listenToKnownFrames();
                scan.askFunctionalAddress();
                scan.askAddresses();
                scan.readValues();
            }
            return scan;
        }
        finally {
            transport.close();
        }
    }


    //****************************************************************************************
    // Steps
    //****************************************************************************************

    private void setUp() throws IOException {
        //ends a monitor mode that is still running
        out.write(0);
        read(300, false);
        version = find(VERSION, ask("atws"), 0);
        //the first answer may get lost after connecting
        if (version == null) version = find(VERSION, ask("atz"), 0);
        if (!isSupported()) return;
        voltage = find(VOLTAGE, ask("atrv"), 1);
        for (String command : new String[]{"ate0", "ats0", "atsp6", "atat1", "atcaf0", "atfcsh79b", "atfcsd300000", "atfcsm1"}) {
            ok(command);
        }
    }

    //all frames, with their ids
    private void listen() throws IOException {
        if (!ok("ath1")) return;
        ok("atcm000");
        ok("atcf000");
        long start = System.nanoTime();
        for (int i = 0; i < MAX_LISTEN_STARTS; i++) {
            int left = LISTEN_MILLIS - (int) ((System.nanoTime() - start) / 1000000L);
            if (left <= 0) break;
            for (String line : monitor(left, false)) {
                Matcher frame = FRAME.matcher(line);
                if (frame.matches()) frames.add(frame.group(1));
            }
        }
        ok("ath0");
    }

    //the rare ones may have been missed among all the others
    private void listenToKnownFrames() throws IOException {
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            if (!ok("atcra" + frame.id)) continue;
            for (String line : monitor(Math.max(400, frame.periodMillis * 2), true)) {
                if (line.matches("([0-9A-F]{2}){1,8}")) frames.add(frame.id);
            }
        }
    }

    private void askFunctionalAddress() throws IOException {
        if (!ok("ath1")) return;
        if (ok("atcm700") && ok("atcf700") && ok("atsh7DF")) {
            functional = new TreeSet<String>();
            for (String line : lines(ask(command(IDENTIFICATION)))) {
                Matcher frame = FRAME.matcher(line);
                //other frames also pass the filter, for example 715
                if (frame.matches() && state(line.substring(3), IDENTIFICATION) != State.SILENT) {
                    functional.add(frame.group(1));
                }
            }
        }
        ok("ath0");
    }

    private void askAddresses() throws IOException {
        int done = 0;
        for (Address address : ADDRESSES) {
            progress.onProgress(done++, ADDRESSES.size());
            answers.add(select(address) ? identify(address) : new Answer(address, State.SILENT, null));
            if (address.isExtended()) ok("atsp6");
        }
        progress.onProgress(done, ADDRESSES.size());
    }

    private Answer identify(Address address) throws IOException {
        String text = joined(ask(command(address.data)));
        State state = state(text, address.data);
        if (state == State.SILENT) {
            //one that the app needs may only know other requests
            for (KangooSignals.Request request : KangooSignals.REQUESTS) {
                if (!request.ecu.requestId.equals(address.request)) continue;
                state = state(joined(ask(command(request.data))), request.data);
                break;
            }
            return new Answer(address, state, null);
        }
        return new Answer(address, state, partNumber(UdsResponse.parse(text, address.data, 8)));
    }

    //the pages need the first ones, the others are only for the log
    private void readValues() throws IOException {
        for (Answer answer : answers) {
            if (answer.state == State.SILENT || answer.address.isExtended()) continue;
            boolean selected = false;
            for (int pass = 0; pass < 2; pass++) {
                for (KangooSignals.Request request : pass == 0 ? KangooSignals.REQUESTS : KangooSignals.LOGGED_ONLY) {
                    if (!request.ecu.requestId.equals(answer.address.request)) continue;
                    if (!selected && !select(answer.address)) break;
                    selected = true;
                    String text = joined(ask(command(request.data)));
                    if (pass == 1) continue;
                    answer.valuesAsked++;
                    if (UdsResponse.parse(text, request.data, request.minLength) != null) answer.valuesRead++;
                }
            }
        }
    }

    private boolean select(Address address) throws IOException {
        if (address.isExtended()) {
            return ok("atsp7") && ok("atcp" + address.request.substring(0, 2))
                    && ok("atsh" + address.request.substring(2)) && ok("atcra" + address.response);
        }
        return ok("atcra" + address.response) && ok("atsh" + address.request) && ok("atfcsh" + address.request);
    }


    //****************************************************************************************
    // Answers
    //****************************************************************************************

    static State state(String text, String request) {
        String service = request.substring(0, 2);
        if (text.startsWith("037F" + service)) return State.REFUSED;
        String positive = "6" + request.substring(1);
        //a single frame, or a first one even if the rest of the answer is missing
        return text.matches("(0[1-7]|1[0-9A-F]{3})" + positive + "[0-9A-F]*") ? State.ANSWERED : State.SILENT;
    }

    //the lower part, 5 characters. Null if there is none.
    static String partNumber(UdsResponse response) {
        if (response == null || !response.contains(7, 0, 8)) return null;
        StringBuilder part = new StringBuilder();
        for (int i = 3; i <= 7; i++) {
            char c = (char) response.unsigned(i, 0, 8);
            if (!(c >= '0' && c <= '9' || c >= 'A' && c <= 'Z')) return null;
            part.append(c);
        }
        return part.toString();
    }


    //****************************************************************************************
    // ELM327
    //****************************************************************************************

    private static String command(String request) {
        return "0" + request.length() / 2 + request;
    }

    private boolean ok(String command) throws IOException {
        return ask(command).toUpperCase(Locale.US).contains("OK");
    }

    //empty if there is no answer
    private String ask(String command) throws IOException {
        //the same check as for everything else that is sent
        if (!BTELMAsyncTask.isAllowed(command + "\r")) throw new IllegalArgumentException("Not a read request");
        out.write((command + "\r").getBytes(StandardCharsets.US_ASCII));
        String answer = read(ANSWER_TIMEOUT, true);
        if (answer != null) {
            unanswered = 0;
            return answer;
        }
        if (++unanswered >= MAX_UNANSWERED) throw new IOException("The ELM327 does not answer any more");
        return "";
    }

    //the lines of the monitor mode up to its end
    private List<String> monitor(int millis, boolean onlyOne) throws IOException {
        out.write("atma\r".getBytes(StandardCharsets.US_ASCII));
        StringBuilder text = new StringBuilder();
        long start = System.nanoTime();
        while (System.nanoTime() - start < millis * 1000000L) {
            int data = next();
            //the ELM327 stopped on its own
            if (data == '>') return lines(text.toString());
            if (data > 0) text.append((char) data);
            if (onlyOne && data == '\r' && !lines(text.toString()).isEmpty()) break;
        }
        out.write(0);
        String rest = read(ANSWER_TIMEOUT, true);
        //the last line may be cut off
        return lines(text + (rest == null ? "" : rest));
    }

    //up to the prompt, or for the given time. Null if there was no prompt.
    private String read(long millis, boolean untilPrompt) throws IOException {
        StringBuilder text = new StringBuilder();
        long start = System.nanoTime();
        while (System.nanoTime() - start < millis * 1000000L) {
            int data = next();
            if (data == '>' && untilPrompt) return text.toString();
            if (data > 0) text.append((char) data);
        }
        return untilPrompt ? null : text.toString();
    }

    //the next character, -1 if there is none at the moment
    private int next() throws IOException {
        if (in.available() > 0) return in.read();
        if (!transport.isConnected()) throw new IOException("Closed");
        try {
            Thread.sleep(2);
        }
        catch (InterruptedException e) {
            throw new IOException("Interrupted");
        }
        return -1;
    }

    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<String>();
        for (String line : text.split("[\r\n]+")) if (!line.trim().isEmpty()) lines.add(line.trim());
        return lines;
    }

    //without the frames that only ask for more time
    private static String joined(String text) {
        StringBuilder joined = new StringBuilder();
        for (String line : lines(text)) if (!line.matches("037F2[12]78.*")) joined.append(line);
        return joined.toString();
    }

    private static String find(Pattern pattern, String text, int group) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(group) : null;
    }
}
