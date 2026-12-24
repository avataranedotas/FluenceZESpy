package pt.alexmol.fluencezespy;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The answers of the car in a file of ElmTrafficLog, and the position of their replay.
 *
 * The position moves on while the replay is playing and connected, see ReplayElmTransport.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class RecordedDrive {

    private static final long DAY = 24 * 3600 * 1000L;

    //12:34:56.789 > command, < answer or # note
    private static final Pattern LINE = Pattern.compile("\\d\\d:\\d\\d:\\d\\d\\.\\d{3} [<>#] .*");
    //length, data and the number of expected lines
    private static final Pattern REQUEST = Pattern.compile("0[1-7]([0-9A-F]{2})+[1-9A-F]?");
    private static final Pattern FRAME = Pattern.compile("([0-9A-F]{2}){1,8}");

    private static final KangooSignals.Request KICK_DOWN = KangooSignals.KICK_DOWN;

    //position in ms and answer, by request header and request or by the id of a broadcast frame
    private final Map<String, TreeMap<Long, String>> answers = new HashMap<>();
    private long duration = 0;

    //guarded by this
    private long position = 0;
    private long positionSetAt = clockMillis();
    private int speed = 1;
    private boolean playing = true;
    private boolean connected = false;

    RecordedDrive(Reader log) throws IOException {
        read(log);
        if (answers.isEmpty()) throw new IOException("No recorded answers");
    }


    //****************************************************************************************
    // Position
    //****************************************************************************************

    long durationMillis() {
        return duration;
    }

    //stays at the end
    synchronized long positionMillis() {
        if (!playing || !connected) return position;
        return Math.min(duration, position + (clockMillis() - positionSetAt) * speed);
    }

    synchronized void moveTo(long millis) {
        position = Math.max(0, Math.min(duration, millis));
        positionSetAt = clockMillis();
    }

    synchronized int speed() {
        return speed;
    }

    //1 = as recorded
    synchronized void setSpeed(int factor) {
        moveTo(positionMillis());
        speed = factor;
    }

    synchronized boolean isPlaying() {
        return playing && positionMillis() < duration;
    }

    //starts again if it is at the end
    synchronized void setPlaying(boolean play) {
        long now = positionMillis();
        moveTo(play && now >= duration ? 0 : now);
        playing = play;
    }

    synchronized void setConnected(boolean isConnected) {
        moveTo(positionMillis());
        connected = isConnected;
    }

    //package private for the tests
    long clockMillis() {
        return System.nanoTime() / 1000000L;
    }


    //****************************************************************************************
    // Answers
    //****************************************************************************************

    //The last answer recorded up to the current position, or the first one if there is none yet. The
    //frames of the answer to a request end with \r. Null if there was never an answer.
    String broadcastFrame(String id) {
        return recorded(id);
    }

    String responseFrames(String header, String request) {
        return recorded(header + request);
    }

    private String recorded(String key) {
        TreeMap<Long, String> all = answers.get(key);
        if (all == null) return null;
        Map.Entry<Long, String> last = all.floorEntry(positionMillis());
        return last == null ? all.firstEntry().getValue() : last.getValue();
    }

    //the positions in ms at which a kick down begins
    List<Long> kickDowns() {
        final List<Long> result = new ArrayList<>();
        TreeMap<Long, String> all = answers.get(KICK_DOWN.ecu.requestId.toUpperCase(Locale.US) + KICK_DOWN.data);
        if (all == null) return result;
        final int[] value = new int[1];
        boolean before = false;
        for (Map.Entry<Long, String> answer : all.entrySet()) {
            value[0] = 0;
            KICK_DOWN.decode(answer.getValue().replace("\r", ""), (event, newValue) -> value[0] = newValue);
            boolean now = value[0] == 1;
            if (now && !before) result.add(answer.getKey());
            before = now;
        }
        return result;
    }


    //****************************************************************************************
    // Recording
    //****************************************************************************************

    private void read(Reader log) throws IOException {
        BufferedReader reader = new BufferedReader(log);
        long start = -1;
        long time = 0;
        String filter = "";
        String header = "";
        String request = null;          //waits for its answer
        boolean monitoring = false;
        List<String> lines = new ArrayList<>();

        String line;
        while ((line = reader.readLine()) != null) {
            if (!LINE.matcher(line).matches()) continue;
            long now = millisOfDay(line);
            if (start < 0) start = now;
            now -= start;
            while (now < time - DAY / 2) now += DAY;        //after midnight
            time = Math.max(time, now);
            duration = time;

            char direction = line.charAt(13);
            String text = line.substring(15).toUpperCase(Locale.US);

            if (direction == '#') {
                //the end of a connection, or only a message
                if (text.startsWith("CONNECT")) request = null;
            }
            else if (direction == '>') {
                if (text.startsWith("\\X00")) continue;
                lines.clear();
                request = null;
                monitoring = text.equals("ATMA");
                if (text.startsWith("ATCRA")) filter = text.substring(5);
                else if (text.startsWith("ATSH")) header = text.substring(4);
                else if (REQUEST.matcher(text).matches()) {
                    int end = 2 + 2 * Character.digit(text.charAt(1), 16);
                    if (end <= text.length()) request = text.substring(2, end);
                }
            }
            else if (monitoring) {
                if (FRAME.matcher(text).matches()) add(filter, time, text);
            }
            else if (request != null) {
                if (text.equals(">")) {
                    String frames = validFrames(lines, request);
                    if (frames != null) add(header + request, time, frames);
                    request = null;
                }
                else lines.add(text);
            }
        }
    }

    private static long millisOfDay(String line) {
        return ((Integer.parseInt(line.substring(0, 2)) * 60L + Integer.parseInt(line.substring(3, 5))) * 60
                + Integer.parseInt(line.substring(6, 8))) * 1000 + Integer.parseInt(line.substring(9, 12));
    }

    //Null if the answer is incomplete, belongs to another request, or is masked like the VIN
    private static String validFrames(List<String> lines, String request) {
        StringBuilder joined = new StringBuilder();
        StringBuilder frames = new StringBuilder();
        for (String line : lines) {
            if (!FRAME.matcher(line).matches()) return null;
            joined.append(line);
            frames.append(line).append('\r');
        }
        boolean refused = joined.toString().startsWith("037F" + request.substring(0, 2));
        return refused || UdsResponse.completeLines(joined.toString(), request) > 0 ? frames.toString() : null;
    }

    private void add(String key, long time, String frames) {
        TreeMap<Long, String> all = answers.get(key);
        if (all == null) answers.put(key, all = new TreeMap<>());
        all.put(time, frames);
    }
}
