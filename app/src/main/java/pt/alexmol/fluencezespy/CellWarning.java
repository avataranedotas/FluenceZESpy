package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Decides when to warn of a low cell voltage or of a large difference between the cells, without Android classes.
 *
 * A warning needs several measurements in a row while the car moves, so that a short load does not trigger it. It
 * ends when the value has clearly recovered. The limits are a choice of the app, not of the manufacturer.
 * The debug version allows limits that normal driving passes, to test the warning in the car.
 */
final class CellWarning {

    static final int LOWEST_VOLTAGE = 3000;             //mV
    static final int HIGHEST_VOLTAGE = BuildConfig.DEBUG ? 4000 : 3600;
    static final int VOLTAGE_STEP = 50;
    static final int DEFAULT_VOLTAGE = 3200;

    static final int LOWEST_DIFFERENCE = BuildConfig.DEBUG ? 20 : 50;    //mV
    static final int HIGHEST_DIFFERENCE = 300;
    static final int DIFFERENCE_STEP = 10;
    static final int DEFAULT_DIFFERENCE = 120;

    static final int OFF = 0;                           //instead of a limit

    private static final int MEASUREMENTS = 3;
    private static final int VOLTAGE_RECOVERY = 50;     //mV
    private static final int DIFFERENCE_RECOVERY = 20;
    private static final long VOICE_PAUSE = 120000;     //ms between two announcements of the same warning
    private static final long MIN_VISIBLE = 10000;      //ms, also if the value recovers at once

    enum Kind { LOW_CELL, DIFFERENCE }

    private static final class State {
        int limit = OFF;
        int count = 0;
        boolean active = false;
        boolean closed = true;      //not visible
        int worst = 0;              //mV, since the warning has started
        long started = 0;
        long announced = 0;
        boolean unspoken = false;   //too soon after the announcement before, to be made up for
        boolean everAnnounced = false;
    }

    private final State low = new State();
    private final State difference = new State();

    private State state(Kind kind) {
        return kind == Kind.LOW_CELL ? low : difference;
    }

    //mV or OFF. A new limit starts again. The release version may find a limit that the debug version has saved.
    void setLimits(int lowVoltage, int cellDifference) {
        setLimit(low, inRange(lowVoltage, LOWEST_VOLTAGE, HIGHEST_VOLTAGE));
        setLimit(difference, inRange(cellDifference, LOWEST_DIFFERENCE, HIGHEST_DIFFERENCE));
    }

    private static int inRange(int limit, int lowest, int highest) {
        return limit == OFF ? OFF : Math.max(lowest, Math.min(highest, limit));
    }

    private static void setLimit(State state, int limit) {
        if (state.limit == limit) return;
        state.limit = limit;
        end(state);
    }

    private static void end(State state) {
        state.count = 0;
        state.active = false;
        state.closed = true;
        state.unspoken = false;
    }

    //the drive has ended, or the connection is lost
    void reset() {
        end(low);
        end(difference);
    }

    //A measurement of the highest and the lowest cell in mV, both from the same answer. Returns the warnings to be
    //announced now. Without plausible values nothing changes.
    List<Kind> update(int highest, int lowest, boolean moving, long millis) {
        List<Kind> announce = new ArrayList<>();
        if (!KangooValues.isCellVoltage(highest) || !KangooValues.isCellVoltage(lowest) || highest < lowest) {
            return announce;
        }
        for (Kind kind : Kind.values()) {
            State state = state(kind);
            if (state.limit == OFF) continue;
            int value = kind == Kind.LOW_CELL ? lowest : highest - lowest;
            if (update(kind, state, value, moving, millis)) announce.add(kind);
        }
        return announce;
    }

    private static boolean update(Kind kind, State state, int value, boolean moving, long millis) {
        boolean isLow = kind == Kind.LOW_CELL;
        if (state.active) {
            state.worst = isLow ? Math.min(state.worst, value) : Math.max(state.worst, value);
            if (isLow ? value >= state.limit + VOLTAGE_RECOVERY : value <= state.limit - differenceRecovery(state.limit)) {
                state.active = false;
                state.count = 0;
                state.unspoken = false;
            }
            return state.unspoken && moving && announce(state, millis);
        }

        if (!moving || (isLow ? value > state.limit : value < state.limit)) {
            state.count = 0;
            return false;
        }
        //a line that is still visible keeps its worst value
        if (state.count == 0 && !isVisible(state, millis)) state.worst = value;
        state.worst = isLow ? Math.min(state.worst, value) : Math.max(state.worst, value);
        if (++state.count < MEASUREMENTS) return false;

        state.active = true;
        state.closed = false;
        state.started = millis;
        state.unspoken = true;
        return announce(state, millis);
    }

    //returns false if the last announcement was too recent
    private static boolean announce(State state, long millis) {
        if (state.everAnnounced && millis - state.announced < VOICE_PAUSE) return false;
        state.unspoken = false;
        state.everAnnounced = true;
        state.announced = millis;
        return true;
    }

    //a limit of 20 mV would else only recover at 0 mV
    private static int differenceRecovery(int limit) {
        return Math.min(DIFFERENCE_RECOVERY, limit / 2);
    }

    boolean isOn() {
        return low.limit != OFF || difference.limit != OFF;
    }

    //a limit is passed, the next measurements should come soon
    boolean isUrgent() {
        return low.count > 0 || difference.count > 0;
    }

    //the value has passed the limit and has not recovered yet
    boolean isActive(Kind kind) {
        return state(kind).active;
    }

    //until the user closes it, or the value has recovered
    boolean isVisible(Kind kind, long millis) {
        return isVisible(state(kind), millis);
    }

    private static boolean isVisible(State state, long millis) {
        return !state.closed && (state.active || millis - state.started < MIN_VISIBLE);
    }

    //the user has closed the line. It comes back with the next warning.
    void close() {
        for (State state : new State[]{low, difference}) {
            state.closed = true;
            state.unspoken = false;
        }
    }

    int worst(Kind kind) {
        return state(kind).worst;
    }

    int limit(Kind kind) {
        return state(kind).limit;
    }

    //like "3.28 V" or "134 mV". The lowest cell is rounded down, so that it is never shown above the limit.
    static String text(Kind kind, int millivolts, Locale locale) {
        return kind == Kind.LOW_CELL ? volts(millivolts, locale) + " V" : millivolts + " mV";
    }

    private static String volts(int millivolts, Locale locale) {
        return String.format(locale, "%.2f", millivolts / 10 / 100.0);
    }

    //what the voice says. Values of the simulation and of a replay start with "Test".
    static String speech(Kind kind, int millivolts, boolean german, boolean test) {
        String text = german ? "Warnung. " : "Warning. ";
        if (test) text = "Test. " + text;
        if (kind == Kind.LOW_CELL) {
            return text + (german ? "Zellspannung niedrig: " + volts(millivolts, Locale.GERMANY) + " Volt."
                    : "Low cell voltage: " + volts(millivolts, Locale.US) + " volts.");
        }
        return text + (german ? "Zelldifferenz: " + millivolts + " Millivolt."
                : "Cell difference: " + millivolts + " millivolts.");
    }
}
