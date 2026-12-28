package pt.alexmol.fluencezespy;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * The values of the car in the units that the screens show: scaling, plausibility limits and
 * calculations. The raw values are those of KangooSignals.Index, see docs/signals-kangoo.md.
 *
 * Every number is NaN if it is unknown or not plausible. Uses no Android classes, so that it can be
 * tested on the JVM.
 */
final class KangooValues {

    static final int UNKNOWN = Integer.MAX_VALUE;
    //shown for an unknown value
    static final String NO_VALUE = "-";

    static final double KM_PER_MILE = 1.609344;
    //km/h, above it the value is not valid
    private static final int MAX_CRUISE_SPEED = 200;

    //battery temperature in degC from which it is shown in orange and in red
    static final double BATTERY_WARM = 28.0;
    static final double BATTERY_HOT = 35.0;

    //A cell is marked as low if it is this much below the mean of all cells, or below the limit.
    //Both in mV. They are a choice of this app, not thresholds of the battery controller.
    static final int LOW_CELL_BELOW_MEAN = 30;
    static final int LOW_CELL_LIMIT = 3000;

    //plausibility limits
    private static final double MAX_POWER = 100.0;              //kW, 3276.8 is a known "invalid"
    private static final double MIN_PACK_VOLTAGE = 200.0;       //V
    private static final double MAX_PACK_VOLTAGE = 420.0;
    private static final int MIN_CELL_VOLTAGE = 1000;           //mV
    private static final int MAX_CELL_VOLTAGE = 4500;
    private static final double MIN_TEMPERATURE = -40.0;        //degC
    private static final double MAX_TEMPERATURE = 100.0;
    //of the motor and the power electronics, which must be shown when they are too hot
    private static final double MAX_DRIVE_TEMPERATURE = 250.0;
    private static final int MAX_DISTANCE = 1000000;            //km
    private static final double MAX_SPEED = 200.0;              //km/h

    //Limits of isCoasting(), a choice of this app. In a recorded drive the motor power crossed zero at about 5 to 10 %
    //of the accelerator, without a pedal the car regenerates.
    private static final double MIN_COASTING_SPEED = 5.0;       //km/h
    private static final double MAX_COASTING_POWER = 1.0;       //kW, in both directions

    //units of the consumption, the positions in R.array.units_array
    static final int KWH_PER_100_KM = 0;
    static final int KWH_PER_100_MILES = 1;
    static final int WH_PER_KM = 2;
    static final int WH_PER_MILE = 3;
    static final int MPGE = 4;
    static final int KM_PER_KWH = 5;
    static final int MILES_PER_KWH = 6;

    //what is shown as range, stored at Index.RANGE_DISPLAY
    static final int RANGE_AS_DISTANCE = 0;
    static final int RANGE_AS_ENERGY = 1;

    private final int[] raw;

    KangooValues(int[] raw) {
        this.raw = raw;
    }


    //****************************************************************************************
    // Helpers
    //****************************************************************************************

    //the raw value multiplied by the factor
    private double scaled(int index, double factor) {
        return raw[index] == UNKNOWN ? Double.NaN : raw[index] * factor;
    }

    //A temperature in degC + 40. The EVC once answered 0 for the external one right after the key was
    //switched, which would be -40 degC. It probably had no value yet.
    private double withOffset(int index) {
        return raw[index] == 0 ? Double.NaN : scaled(index, 1.0) - 40.0;
    }

    private static double within(double value, double min, double max) {
        return value >= min && value <= max ? value : Double.NaN;
    }

    private static double temperature(double value) {
        return within(value, MIN_TEMPERATURE, MAX_TEMPERATURE);
    }

    private static double driveTemperature(double value) {
        return within(value, MIN_TEMPERATURE, MAX_DRIVE_TEMPERATURE);
    }

    private static double power(double value) {
        return within(value, 0.0, MAX_POWER);
    }

    static boolean isKnown(double value) {
        return !Double.isNaN(value);
    }

    static String text(double value, int decimals, String unit) {
        return isKnown(value) ? String.format("%." + decimals + "f", value) + unit : NO_VALUE;
    }

    //an integer without scaling, for example a counter
    String count(int index) {
        return count(index, "");
    }

    String count(int index, String unit) {
        return raw[index] == UNKNOWN ? NO_VALUE : raw[index] + unit;
    }

    //the characters of an identification, the first one is in the highest byte
    String characters(int index, int count) {
        if (raw[index] == UNKNOWN) return NO_VALUE;
        StringBuilder text = new StringBuilder();
        for (int i = count - 1; i >= 0; i--) {
            char c = (char) (raw[index] >> 8 * i & 0xFF);
            text.append(c >= ' ' && c <= '~' ? c : '?');
        }
        return text.toString();
    }

    static String distanceText(double km, int decimals, boolean miles) {
        return miles ? text(km / KM_PER_MILE, decimals, "mi") : text(km, decimals, "km");
    }


    //****************************************************************************************
    // State of the car
    //****************************************************************************************

    boolean isCharging() {
        return KangooSignals.isCharging(raw[Index.TIME_TO_FULL_CHARGE]);
    }

    //only valid while isCharging()
    int minutesToFull() {
        return raw[Index.TIME_TO_FULL_CHARGE];
    }

    //A, unknown if no charging cable is connected
    double evseCurrent() {
        return within(scaled(Index.EVSE_PILOT_CURRENT, 1.0), 1.0, 47.0);
    }

    //False if the key is off and nothing points to charging. The values of the inverter and the
    //currents are then left over from the last drive. The pilot current is needed because the time
    //to full charge does not count above 900 minutes.
    boolean isActive() {
        return raw[Index.KEY_STATE] != 0 || isCharging() || isKnown(evseCurrent());
    }

    boolean isBatteryFailure() {
        return raw[Index.HV_BATTERY_STATUS] == 2;
    }

    //0 = none, UNKNOWN also if the car reports the level as unavailable
    int insulationFailureLevel() {
        int level = raw[Index.INSULATION_LEVEL];
        return level >= 0 && level <= 2 ? level : UNKNOWN;
    }

    //the insulation of the high voltage network, MOhm
    double insulationResistance() {
        return scaled(Index.INSULATION_RESISTANCE, 0.0001);
    }


    //****************************************************************************************
    // Battery
    //****************************************************************************************

    double soc() {
        return scaled(Index.SOC, 0.0001);
    }

    double dashboardSoc() {
        return scaled(Index.DASHBOARD_SOC, 1.0);
    }

    //kWh
    double availableEnergy() {
        return scaled(Index.AVAILABLE_ENERGY, 0.1);
    }

    //kWh, estimated from the available energy, or from the capacity if the battery is rather empty
    double estimatedFullEnergy() {
        if (isEstimatedFromCapacity()) return capacity() * 322.0 / 1000.0;
        return availableEnergy() / soc() * 100.0;
    }

    boolean isEstimatedFromCapacity() {
        return soc() <= 25.0;
    }

    //V, the sum of all cells
    double packVoltage() {
        return within(scaled(Index.SUM_OF_CELL_VOLTAGES, 0.01), MIN_PACK_VOLTAGE, MAX_PACK_VOLTAGE);
    }

    //A, negative while charging
    double batteryCurrent() {
        return scaled(Index.BATTERY_CURRENT, 0.001);
    }

    //kW, negative while charging
    double batteryPower() {
        return batteryCurrent() * packVoltage() / 1000.0;
    }

    double maxChargePower() {
        return power(scaled(Index.MAX_CHARGE_POWER, 0.1));
    }

    double inputPossiblePower() {
        return power(scaled(Index.INPUT_POSSIBLE_POWER, 0.01));
    }

    double outputPossiblePower() {
        return power(scaled(Index.OUTPUT_POSSIBLE_POWER, 0.01));
    }

    //%
    double stateOfHealth() {
        return scaled(Index.STATE_OF_HEALTH, 0.5);
    }

    //Ah
    double capacity() {
        return scaled(Index.PRESENT_FULL_CAPACITY, 0.0001);
    }

    //for the degradation coefficients, %
    double percent(int index) {
        return scaled(index, 0.01);
    }

    //battery swaps, 16383 stands for none. The counter is 1 with the first battery (D20).
    String quickDrops() {
        int count = raw[Index.QUICK_DROPS];
        if (count == UNKNOWN) return NO_VALUE;
        return count == 16383 ? "0" : String.valueOf(Math.max(0, count - 1));
    }

    double batteryTemperature() {
        return temperature(scaled(Index.OVER_CURRENT_HEAT, 0.1));
    }

    //one of the four sensors or the minimum
    double batterySensor(int index) {
        return temperature(scaled(index, 1.0));
    }

    //km, how far the battery has been driven
    double batteryMileage() {
        double km = scaled(Index.BATTERY_MILEAGE, 1.0);
        return km >= 0.0 && km < MAX_DISTANCE ? km : Double.NaN;
    }


    //****************************************************************************************
    // Cells
    //****************************************************************************************

    static boolean isCellVoltage(int millivolts) {
        return millivolts >= MIN_CELL_VOLTAGE && millivolts <= MAX_CELL_VOLTAGE;
    }

    //V
    double highestCell() {
        return cellVoltage(Index.MAX_CELL_VOLTAGE);
    }

    double lowestCell() {
        return cellVoltage(Index.MIN_CELL_VOLTAGE);
    }

    double meanCell() {
        return packVoltage() / KangooSignals.CELLS;
    }

    private double cellVoltage(int index) {
        return isCellVoltage(raw[index]) ? raw[index] / 1000.0 : Double.NaN;
    }

    //mV
    double cellDifference() {
        return (highestCell() - lowestCell()) * 1000.0;
    }

    //V, the "JV" of the original app: 1.5 times the distance of the highest cell below the mean
    double judgementVoltage() {
        return meanCell() - 1.5 * (highestCell() - meanCell());
    }

    //mV, NaN if there is no plausible voltage
    static double meanOfCells(short[] millivolts) {
        int sum = 0;
        int count = 0;
        for (short voltage : millivolts) {
            if (!isCellVoltage(voltage)) continue;
            sum += voltage;
            count++;
        }
        return count == 0 ? Double.NaN : (double) sum / count;
    }

    static boolean isLowCell(int millivolts, double mean) {
        return isCellVoltage(millivolts)
                && (millivolts < LOW_CELL_LIMIT || mean - millivolts >= LOW_CELL_BELOW_MEAN);
    }


    //****************************************************************************************
    // 12 V network and heater
    //****************************************************************************************

    double voltage12V() {
        return scaled(Index.VOLTAGE_12V_BATTERY, 0.001);
    }

    double dcdcCurrent() {
        return scaled(Index.DCDC_CURRENT, 1.0 / 64.0);
    }

    //W, output of the DC/DC converter
    double dcdcOutputPower() {
        return dcdcCurrent() * voltage12V();
    }

    //%
    double dcdcLoad() {
        return scaled(Index.DCDC_LOAD, 1.0 / 2.55);
    }

    double dcdcTemperature() {
        return driveTemperature(scaled(Index.DCDC_TEMPERATURE, 1.0 / 64.0));
    }

    //kW, taken from the high voltage battery. Assumes 10 % losses, as the original app does.
    double dcdcInputPower() {
        return dcdcOutputPower() * 1.10 / 1000.0;
    }

    //kW. The original app takes the two highest values as invalid.
    double heaterPower() {
        return within(scaled(Index.HEATER_POWER, 0.025), 0.0, 6.34);
    }

    double heatWaterTemperature() {
        return temperature(withOffset(Index.HEAT_WATER_TEMPERATURE));
    }

    //kW, everything but the motor
    double auxiliaryPower() {
        return dcdcInputPower() + heaterPower();
    }

    double externalTemperature() {
        return temperature(withOffset(Index.EXTERNAL_TEMPERATURE));
    }


    //****************************************************************************************
    // Driving
    //****************************************************************************************

    //What the car reports until the next service. The highest number is taken as "no value".
    //It is not known whether 0 months means "due" or "not known", see D16.
    String service(boolean miles) {
        double km = within(scaled(Index.SERVICE_DISTANCE, 1.0), 0.0, 0xFFFE);
        double months = within(scaled(Index.SERVICE_MONTHS, 1.0), 0.0, 0xFE);
        if (!isKnown(km) && !isKnown(months)) return NO_VALUE;
        return ServiceDates.distance(km, miles) + " / " + text(months, 0, months == 1.0 ? " month" : " months");
    }

    //the raw value, false if it is unknown or not plausible
    static boolean isMoving(int speed) {
        return speed > 0 && speed <= MAX_SPEED * 100.0;
    }

    //km/h
    double speed() {
        return within(scaled(Index.VEHICLE_SPEED, 0.01), 0.0, MAX_SPEED);
    }

    //rpm
    double motorSpeed() {
        return scaled(Index.MOTOR_SPEED, 10.0);
    }

    //kW, negative when braking
    double tractionPower() {
        return scaled(Index.POWER_TRAIN_CURRENT, 1.0 / 16.0) * scaled(Index.DC_HIGH_VOLTAGE, 1.0 / 32.0) / 1000.0;
    }

    //kW, of the battery while charging, otherwise of the motor
    double currentPower() {
        return isCharging() ? batteryPower() : tractionPower();
    }

    double inverterTemperature() {
        return driveTemperature(scaled(Index.INVERTER_TEMPERATURE, 1.0 / 64.0));
    }

    double statorTemperature() {
        return driveTemperature(scaled(Index.STATOR_TEMPERATURE, 1.0 / 64.0));
    }

    //km, as the dashboard shows it
    double odometer() {
        double km = scaled(Index.ODOMETER, 1.0);
        return km > 0.0 && km < MAX_DISTANCE ? km : Double.NaN;
    }

    //km, the counter of the EVC
    double evcOdometer() {
        double km = scaled(Index.EVC_ODOMETER, 1.0);
        return km > 0.0 && km < MAX_DISTANCE ? km : Double.NaN;
    }

    //kWh since the car was new
    double energyConsumed() {
        return scaled(Index.ENERGY_CONSUMED, 0.001);
    }

    //km and kWh since the trip was reset in the car
    double tripDistance() {
        double km = scaled(Index.TRIP_DISTANCE, 0.0001);
        return km >= 0.0 ? km : Double.NaN;
    }

    double tripEnergy() {
        return scaled(Index.TRIP_ENERGY, 0.001);
    }

    boolean isKeyOn() {
        return raw[Index.KEY_STATE] == 1;
    }

    //the driver has switched on the eco mode
    boolean isEcoMode() {
        return isKeyOn() && raw[Index.ECO_MODE] == 1;
    }

    //the accelerator pedal is pressed beyond the resistance at its end
    boolean isKickDown() {
        return isKeyOn() && raw[Index.KICK_DOWN] == 1;
    }

    //%, 100 = pressed to the end, also during a kick down
    double accelerator() {
        return isKeyOn() ? within(scaled(Index.ACCELERATOR, 0.1), 0.0, 100.0) : Double.NaN;
    }

    enum Brake { UNKNOWN, RELEASED, PRESSED }

    //The car only tells whether the pedal is pressed, not how far. 2 = pressed, 4 = confirmed.
    Brake brake() {
        if (!isKeyOn()) return Brake.UNKNOWN;
        switch (raw[Index.BRAKE_PEDAL]) {
            case 1:
                return Brake.RELEASED;
            case 2:
            case 4:
                return Brake.PRESSED;
            default:
                return Brake.UNKNOWN;
        }
    }

    //the car rolls, and the motor neither drives nor regenerates. An unknown value counts as no.
    boolean isCoasting() {
        return isKeyOn() && brake() != Brake.PRESSED && speed() >= MIN_COASTING_SPEED
                && Math.abs(tractionPower()) <= MAX_COASTING_POWER;
    }

    enum Cruise { OFF, ACTIVE, WAITING, FAILURE }

    //of the cruise control or the speed limiter, only one of them can be on
    Cruise cruiseState() {
        if (!isKeyOn()) return Cruise.OFF;
        switch (raw[Index.CRUISE_STATE]) {
            case 1:             //limiter, also if the car is faster
            case 4:
                return Cruise.ACTIVE;
            case 2:             //limiter, no speed set yet or suspended
            case 5:
                return Cruise.WAITING;
            case 3:             //limiter
            case 6:
                return Cruise.FAILURE;
            default:            //0 = both off, 7 = the car has none
                return Cruise.OFF;
        }
    }

    boolean isSpeedLimiter() {
        return raw[Index.CRUISE_STATE] >= 1 && raw[Index.CRUISE_STATE] <= 3;
    }

    //km/h, NaN if none is set. The car forgets the speed when the key is switched off, so it counts only after
    //the cruise control or the speed limiter was active in this drive.
    double cruiseSpeed() {
        if (raw[Index.CRUISE_SPEED_SET] != 1) return Double.NaN;
        int speed = raw[Index.CRUISE_SPEED];
        return speed > 0 && speed <= MAX_CRUISE_SPEED ? speed : Double.NaN;
    }

    //empty if both are off
    String cruiseText(boolean miles) {
        Cruise state = cruiseState();
        if (state == Cruise.OFF) return "";
        String text = isSpeedLimiter() ? "Speed limiter" : "Cruise control";
        if (state == Cruise.FAILURE) return text + ": failure";
        double speed = cruiseSpeed();
        if (isKnown(speed)) text += " " + text(miles ? speed / KM_PER_MILE : speed, 0, miles ? " mph" : " km/h");
        return state == Cruise.WAITING ? text + " (standby)" : text;
    }

    //why the car does not get ready to drive, empty if there is no reason
    String startRefusal() {
        if (!isKeyOn() || isInverterOn()) return "";
        return refusalText(raw[Index.START_REFUSAL]);
    }

    //empty if there is none, also for the entries of the journal
    static String refusalText(int reason) {
        switch (reason) {
            case 1:
                return "charging cable plugged in";
            case 2:
                return "steering lock";
            case 3:
                return "selector lever not in N";
            case 4:
                return "selector lever not in P";
            case 5:
                return "battery locked";
            case 6:
                return "motor";
            default:
                return "";
        }
    }

    boolean isInverterOn() {
        return isKeyOn() && raw[Index.INVERTER_ACTIVATION] == 1;
    }


    //****************************************************************************************
    // Calculated by DriveStatistics
    //****************************************************************************************

    //kW, 0 if there was none in this drive
    double maxTractionPower() {
        return raw[Index.MAX_TRACTION_POWER] == UNKNOWN ? 0.0 : raw[Index.MAX_TRACTION_POWER] * 0.1;
    }

    double maxRegeneration() {
        return raw[Index.MAX_REGENERATION] == UNKNOWN ? 0.0 : raw[Index.MAX_REGENERATION] * 0.1;
    }

    //km/h
    double averageSpeed() {
        return scaled(Index.AVERAGE_SPEED, 0.1);
    }

    //km that the counter of the EVC is ahead of the dashboard, 0 as long as it is unknown
    int odometerOffset() {
        return raw[Index.ODOMETER_OFFSET] == UNKNOWN ? 0 : raw[Index.ODOMETER_OFFSET];
    }

    //ms since 1970, 0 if it is unknown when the trip was reset
    long tripStart() {
        return raw[Index.TRIP_START] == UNKNOWN ? 0L : raw[Index.TRIP_START] * 1000L;
    }


    //****************************************************************************************
    // Consumption in kWh/100 km, and range
    //****************************************************************************************

    static double consumption(double kwh, double km) {
        return km > 0.0 ? kwh / km * 100.0 : Double.NaN;
    }

    double lifetimeConsumption() {
        return consumption(energyConsumed(), odometer());
    }

    //the average that the car shows
    double averageConsumption() {
        return scaled(Index.AVERAGE_CONSUMPTION, 0.1);
    }

    //km. The car shows no range below 10 km.
    double range() {
        double km = scaled(Index.RANGE, 1.0);
        return km > 9.0 ? km : Double.NaN;
    }

    //in the unit chosen in the settings, limited to what fits on the screen
    static double convertConsumption(double kwhPer100km, int unit) {
        switch (unit) {
            case KWH_PER_100_MILES:
                return limit(kwhPer100km, 99.99) * KM_PER_MILE;
            case WH_PER_KM:
                return limit(kwhPer100km, 99.99) * 10.0;
            case WH_PER_MILE:
                return limit(kwhPer100km, 99.99) * 10.0 * KM_PER_MILE;
            case MPGE:
                return limit(2094.021 / kwhPer100km, 999.0);
            case KM_PER_KWH:
                return limit(100.0 / kwhPer100km, 99.99);
            case MILES_PER_KWH:
                return limit(100.0 / kwhPer100km, 99.99) / KM_PER_MILE;
            default:
                return limit(kwhPer100km, 99.99);
        }
    }

    //NaN stays NaN
    private static double limit(double value, double max) {
        return Math.max(-max, Math.min(max, value));
    }

    //without the unit. The decimals only count for the units with small numbers.
    static String consumptionText(double kwhPer100km, int unit, int decimals) {
        boolean large = unit == WH_PER_KM || unit == WH_PER_MILE || unit == MPGE;
        return text(convertConsumption(kwhPer100km, unit), large ? 0 : decimals, "");
    }
}
