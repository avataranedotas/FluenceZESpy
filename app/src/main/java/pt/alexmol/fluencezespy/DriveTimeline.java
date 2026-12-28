package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;

/**
 * When eco mode, kick down, lights, cruise control and speed limiter were on in a recorded drive, as three lines
 * over its time. A time in which a value was not read, for example in the high speed mode, has no section.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
final class DriveTimeline {

    static final int LINES = 3;

    enum State {
        OFF, ECO, KICK_DOWN, LOW_BEAM, HIGH_BEAM, CRUISE_CONTROL, SPEED_LIMITER
    }

    static final class Section {
        final int line;
        final State state;
        final long start;       //ms
        long end;

        private Section(int line, State state, long start, long end) {
            this.line = line;
            this.state = state;
            this.start = start;
            this.end = end;
        }
    }

    //null if the answer does not have the value
    private interface Decoder {
        State state(String frames);
    }

    final long duration;        //ms
    //in the order in which they are drawn, a later one can cover an earlier one
    final List<Section> sections;

    /**
     * @param answers position in ms and frames by request header and request, as in RecordedDrive
     */
    DriveTimeline(Map<String, ? extends SortedMap<Long, String>> answers, long duration) {
        this.duration = duration;
        List<Section> all = new ArrayList<>();
        //usually every second, longer while everything is read once a minute
        add(all, 0, answers.get("7E4223452"), 1000, 15000, frames -> choose(value(frames, "223452", 4, 4, 7, 1), 1, State.ECO));
        //over the eco mode, which stays on during a kick down
        for (Section section : sections(0, answers.get("7E4222C2C"), 1000, 5000,
                frames -> choose(value(frames, "222C2C", 4, 4, 7, 1), 1, State.KICK_DOWN))) {
            if (section.state != State.OFF) all.add(section);
        }
        //every ten seconds, and only if the traffic is logged
        add(all, 1, answers.get("7432110"), 10000, 30000, frames -> {
            int beams = value(frames, "2110", 19, 7, 6, 2);
            return beams < 0 ? null : (beams & 1) == 1 ? State.HIGH_BEAM : beams == 2 ? State.LOW_BEAM : State.OFF;
        });
        //standby is not shown
        add(all, 2, answers.get("7E422204C"), 1000, 15000, frames -> {
            int cruise = value(frames, "22204C", 4, 4, 5, 3);
            return cruise == 1 ? State.SPEED_LIMITER : choose(cruise, 4, State.CRUISE_CONTROL);
        });
        sections = Collections.unmodifiableList(all);
    }

    private static State choose(int value, int on, State state) {
        return value < 0 ? null : value == on ? state : State.OFF;
    }

    //-1 if the car refused the request
    private static int value(String frames, String request, int minLength, int firstByte, int bitOffset, int bitCount) {
        UdsResponse response = UdsResponse.parse(frames.replace("\r", ""), request, minLength);
        return response == null ? -1 : (int) response.unsigned(firstByte, bitOffset, bitCount);
    }

    private void add(List<Section> all, int line, SortedMap<Long, String> answers, long period, long longest, Decoder decoder) {
        all.addAll(sections(line, answers, period, longest, decoder));
    }

    /**
     * An answer counts until the next one.
     *
     * @param period  how long it counts if there is no next one, or only a much later one
     * @param longest the time to the next answer that is still accepted
     */
    private List<Section> sections(int line, SortedMap<Long, String> answers, long period, long longest, Decoder decoder) {
        List<Section> result = new ArrayList<>();
        if (answers == null) return result;
        Section last = null;
        long before = 0;        //time of the last answer
        for (Map.Entry<Long, String> answer : answers.entrySet()) {
            State state = decoder.state(answer.getValue());
            if (state == null) continue;
            long time = answer.getKey();
            boolean connected = last != null && time - before <= longest;
            if (connected) last.end = time;
            if (!connected || last.state != state) {
                last = new Section(line, state, time, time);
                result.add(last);
            }
            last.end = Math.min(duration, time + period);
            before = time;
        }
        return result;
    }
}
