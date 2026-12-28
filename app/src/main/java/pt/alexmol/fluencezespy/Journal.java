package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The lists that the vehicle controller keeps itself: the last ten charges, the energy counters at each of them
 * and the last five refused starts, see D19 and D13 in docs/signals-kangoo.md. The car stores no date.
 *
 * Uses no Android classes, so that it can be tested on the JVM.
 */
final class Journal {

    static final int CHARGES = 10;
    static final int REFUSALS = 5;

    //lists with one value for each charge
    static final int ODOMETER = 0;              //km
    static final int END = 1;                   //0 nominal, 1 unplugged, 2 power cut, 3 failure
    static final int TYPE = 2;                  //0 slow, 1 quick, 2 quick drop, 3 unknown
    static final int SOC = 3;                   //0.2 %
    static final int TEMPERATURE = 4;           //degC + 40
    static final int DURATION = 5;              //min
    static final int ENERGY_ODOMETER = 6;       //km, belongs to the four energies
    static final int BATTERY_ENERGY = 7;        //0.01 kWh, counters that start again with a reset of the trip
    static final int MOTOR_ENERGY = 8;
    static final int HEATING_ENERGY = 9;
    static final int DCDC_ENERGY = 10;
    private static final int LISTS = 11;

    //the values as the car sends them: list after list, then the refused starts, each with the oldest first
    static final int FIRST_REFUSAL = LISTS * CHARGES;
    static final int SIZE = FIRST_REFUSAL + REFUSALS;

    //the average means nothing after a few hundred metres
    private static final double MIN_DISTANCE = 5.0;             //km
    private static final double MIN_CONSUMPTION = 5.0;          //kWh/100 km
    private static final double MAX_CONSUMPTION = 99.9;
    private static final int MAX_DISTANCE = 1000000;            //km
    private static final int MAX_DURATION = 6000;               //min
    private static final int INVALID_ENERGY = 0xFFFF;
    //the counter of the battery can go back a little without a drive
    private static final int ENERGY_TOLERANCE = 5;              //0.01 kWh

    private final int[] raw;
    private final int odometerOffset;

    Journal(int[] raw) {
        this(raw, 0);
    }

    //the offset is the one of KangooValues.odometerOffset()
    Journal(int[] raw, int odometerOffset) {
        this.raw = raw;
        this.odometerOffset = odometerOffset;
    }

    static int[] empty() {
        int[] values = new int[SIZE];
        Arrays.fill(values, KangooValues.UNKNOWN);
        return values;
    }

    //entry 0 is the oldest one
    static int position(int list, int entry) {
        return list * CHARGES + entry;
    }

    //row 0 is the newest charge
    private int value(int list, int row) {
        return raw[position(list, CHARGES - 1 - row)];
    }

    private double scaled(int list, int row, double factor, double offset, double min, double max) {
        int value = value(list, row);
        double result = value * factor + offset;
        return value != KangooValues.UNKNOWN && result >= min && result <= max ? result : Double.NaN;
    }


    //****************************************************************************************
    // Charges
    //****************************************************************************************

    //a new car has not filled the list yet
    boolean hasCharge(int row) {
        return row >= 0 && row < CHARGES && KangooValues.isKnown(odometer(row));
    }

    //km, the counter of the EVC
    double odometer(int row) {
        return scaled(ODOMETER, row, 1.0, 0.0, 1.0, MAX_DISTANCE);
    }

    //km, as the dashboard shows them
    double dashboardOdometer(int row) {
        double km = odometer(row) - odometerOffset;
        return km >= 0.0 ? km : Double.NaN;
    }

    String type(int row) {
        switch (value(TYPE, row)) {
            case 0:
                return "Slow";
            case 1:
                return "Quick";
            case 2:
                return "Swap";
            default:
                return KangooValues.NO_VALUE;
        }
    }

    String end(int row) {
        switch (value(END, row)) {
            case 0:
                return "Normal";
            case 1:
                return "Unplugged";
            case 2:
                return "Power cut";
            case 3:
                return "Failure";
            default:
                return KangooValues.NO_VALUE;
        }
    }

    //the car or the supply has ended the charge
    boolean isInterrupted(int row) {
        return value(END, row) == 2 || value(END, row) == 3;
    }

    //%
    double soc(int row) {
        return scaled(SOC, row, 0.2, 0.0, 0.0, 100.0);
    }

    //degC
    double temperature(int row) {
        return scaled(TEMPERATURE, row, 1.0, -40.0, -39.0, 100.0);
    }

    //hours and minutes
    String duration(int row) {
        double minutes = scaled(DURATION, row, 1.0, 0.0, 0.0, MAX_DURATION);
        if (!KangooValues.isKnown(minutes)) return KangooValues.NO_VALUE;
        int whole = (int) minutes;
        return whole / 60 + ":" + (whole % 60 < 10 ? "0" : "") + whole % 60;
    }


    //****************************************************************************************
    // What was driven and used between a charge and the one before
    //****************************************************************************************

    boolean hasDrive(int row) {
        return hasCharge(row) && hasCharge(row + 1) && KangooValues.isKnown(distance(row));
    }

    //km
    double distance(int row) {
        if (!hasCharge(row) || !hasCharge(row + 1)) return Double.NaN;
        double km = odometer(row) - odometer(row + 1);
        return km >= 0.0 ? km : Double.NaN;
    }

    //kWh, unknown if the counters started again in the meantime, as far as this can be seen
    double energy(int list, int row) {
        return areCountersValid(row) ? Math.max(0, difference(list, row)) / 100.0 : Double.NaN;
    }

    //kWh/100 km
    double consumption(int row) {
        double km = distance(row);
        return km >= MIN_DISTANCE ? KangooValues.consumption(energy(BATTERY_ENERGY, row), km) : Double.NaN;
    }

    private int difference(int list, int row) {
        return value(list, row) - value(list, row + 1);
    }

    //a reset of the trip sets all four back
    private boolean areCountersValid(int row) {
        if (!hasDrive(row)) return false;
        //the energies have their own odometers, both lists must be about the same charges
        if (value(ENERGY_ODOMETER, row) != value(ODOMETER, row)
                || value(ENERGY_ODOMETER, row + 1) != value(ODOMETER, row + 1)) return false;
        for (int list = BATTERY_ENERGY; list <= DCDC_ENERGY; list++) {
            if (!isEnergy(value(list, row)) || !isEnergy(value(list, row + 1))) return false;
            if (difference(list, row) < -ENERGY_TOLERANCE) return false;
        }
        double km = distance(row);
        if (km < MIN_DISTANCE) return true;
        double consumption = KangooValues.consumption(difference(BATTERY_ENERGY, row) / 100.0, km);
        return consumption >= MIN_CONSUMPTION && consumption <= MAX_CONSUMPTION;
    }

    private static boolean isEnergy(int value) {
        return value >= 0 && value < INVALID_ENERGY;
    }


    //****************************************************************************************
    // Refused starts
    //****************************************************************************************

    //the newest first, without empty entries
    List<String> refusals() {
        List<String> reasons = new ArrayList<String>();
        for (int entry = REFUSALS - 1; entry >= 0; entry--) {
            String reason = KangooValues.refusalText(raw[FIRST_REFUSAL + entry]);
            if (!reason.isEmpty()) reasons.add(Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
        }
        return reasons;
    }
}
