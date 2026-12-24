package pt.alexmol.fluencezespy;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * Values that the car does not provide: the highest powers and the average speed of a drive, when the trip
 * was reset, and whether the speed of the cruise control was set in this drive. A drive lasts as long as the key is on. The results are stored with the values of
 * the car, see KangooSignals.Index.
 *
 * Uses no Android classes, so that it can be tested on the JVM.
 */
final class DriveStatistics {

    //s, after a longer time without values a new drive starts
    static final int MAX_GAP = 600;
    //s, before that the average speed says nothing
    static final int MIN_DURATION = 10;
    //0.0001 km, below that the trip counts as just reset
    static final int NEW_TRIP = 7500;
    //kW, more is not plausible
    private static final double MAX_POWER = 100.0;

    private static final int UNKNOWN = KangooValues.UNKNOWN;

    private DriveStatistics() {
    }

    //to be called after the value at the index has changed
    static void update(int[] values, int index, long milliseconds) {
        int now = (int) (milliseconds / 1000L);
        switch (index) {
            case Index.KEY_STATE:
                if (values[Index.KEY_STATE] == 1) continueDrive(values, now);
                else values[Index.DRIVE_START] = UNKNOWN;
                break;
            case Index.CRUISE_STATE:
                KangooValues.Cruise cruise = new KangooValues(values).cruiseState();
                if (cruise == KangooValues.Cruise.ACTIVE) values[Index.CRUISE_SPEED_SET] = 1;
                break;
            case Index.TRIP_DISTANCE:
                updateTrip(values, now);
                updateSpeed(values, now);
                break;
            case Index.POWER_TRAIN_CURRENT:
                updatePower(values);
                break;
            default:
                break;
        }
    }

    private static void continueDrive(int[] values, int now) {
        int gap = values[Index.DRIVE_LAST_UPDATE] == UNKNOWN ? UNKNOWN : now - values[Index.DRIVE_LAST_UPDATE];
        if (values[Index.DRIVE_START] == UNKNOWN || gap < 0 || gap > MAX_GAP) {
            values[Index.DRIVE_START] = now;
            values[Index.DRIVE_START_DISTANCE] = UNKNOWN;
            values[Index.AVERAGE_SPEED] = UNKNOWN;
            values[Index.MAX_TRACTION_POWER] = UNKNOWN;
            values[Index.MAX_REGENERATION] = UNKNOWN;
            values[Index.CRUISE_SPEED_SET] = UNKNOWN;
        }
        values[Index.DRIVE_LAST_UPDATE] = now;
    }

    private static void updateTrip(int[] values, int now) {
        int distance = values[Index.TRIP_DISTANCE];
        int before = values[Index.LAST_TRIP_DISTANCE];
        if (distance == UNKNOWN || distance < 0) return;

        boolean reset = before != UNKNOWN && distance < before;
        //the reset itself was not seen if the trip is already longer
        if (reset) values[Index.TRIP_START] = UNKNOWN;
        if (distance < NEW_TRIP && values[Index.KEY_STATE] == 1) values[Index.TRIP_START] = now;
        if (reset) {
            values[Index.DRIVE_START_DISTANCE] = UNKNOWN;
            values[Index.AVERAGE_SPEED] = UNKNOWN;
        }
        values[Index.LAST_TRIP_DISTANCE] = distance;
    }

    private static void updateSpeed(int[] values, int now) {
        int distance = values[Index.TRIP_DISTANCE];
        if (values[Index.KEY_STATE] != 1 || distance == UNKNOWN || distance < 0) return;

        continueDrive(values, now);
        if (values[Index.DRIVE_START_DISTANCE] == UNKNOWN) {
            values[Index.DRIVE_START] = now;
            values[Index.DRIVE_START_DISTANCE] = distance;
            return;
        }
        int duration = now - values[Index.DRIVE_START];
        if (duration < MIN_DURATION) return;
        double km = (distance - values[Index.DRIVE_START_DISTANCE]) / 10000.0;
        values[Index.AVERAGE_SPEED] = (int) Math.round(km / duration * 3600.0 * 10.0);
    }

    private static void updatePower(int[] values) {
        double power = new KangooValues(values).tractionPower();
        if (values[Index.KEY_STATE] != 1 || !(Math.abs(power) <= MAX_POWER)) return;
        int index = power < 0.0 ? Index.MAX_REGENERATION : Index.MAX_TRACTION_POWER;
        int tenths = (int) Math.round(Math.abs(power) * 10.0);
        if (values[index] == UNKNOWN || tenths > values[index]) values[index] = tenths;
    }
}
