package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * Where a value on the screen comes from, for tests at the car:
 *
 * <pre>
 * 7bb:2101:HV_A        response id of the ECU, request, short name
 * 654:42-51:RANGE      broadcast frame, first and last bit, short name. Bit 0 is the MSB of the first byte
 * calc:HV_KW           calculated by the app, the details name the sources
 * </pre>
 *
 * Ids and requests are taken from KangooSignals, only the short names are defined here. They are made up for
 * this app.
 *
 * Uses no Android classes except for the ids of the views, so that it can be tested on the JVM.
 */
final class SignalOrigin {

    //the refused starts of the journal, see ofJournal()
    private static final int REFUSALS = KangooSignals.EVENT_JOURNAL + Journal.FIRST_REFUSAL - KangooSignals.EVENT_OFFSET;

    //the short name of each index that comes from the car
    private static final Map<Integer, String> NAMES = new HashMap<Integer, String>();

    static {
        //battery controller
        name(Index.BATTERY_CURRENT, "HV_A");
        name(Index.INPUT_POSSIBLE_POWER, "MAX_IN_KW");
        name(Index.OUTPUT_POSSIBLE_POWER, "MAX_OUT_KW");
        name(Index.SUM_OF_CELL_VOLTAGES, "CELLS_V");
        name(Index.VOLTAGE_12V_BATTERY, "12V_V");
        name(Index.INTERNAL_RESISTANCE, "HV_R");
        name(Index.SOC, "SOC");
        name(Index.PRESENT_FULL_CAPACITY, "CAP_AH");
        name(Index.MAX_CHARGE_POWER, "MAX_CHG_KW");
        name(Index.OVER_CURRENT_HEAT, "BAT_T");
        name(Index.MAX_CELL_VOLTAGE, "CELL_MAX");
        name(Index.MIN_CELL_VOLTAGE, "CELL_MIN");
        name(Index.BATTERY_TEMPERATURE_1, "BAT_T1");
        name(Index.BATTERY_TEMPERATURE_2, "BAT_T2");
        name(Index.BATTERY_TEMPERATURE_3, "BAT_T3");
        name(Index.BATTERY_TEMPERATURE_4, "BAT_T4");
        name(Index.MIN_BATTERY_TEMPERATURE, "BAT_TMIN");
        name(Index.DEGRADATION_RESISTANCE, "DEG_R");
        name(Index.DEGRADATION_CAPACITY, "DEG_AH");
        name(Index.STATE_OF_HEALTH, "SOH");
        name(Index.BATTERY_MILEAGE, "BAT_KM");
        name(Index.LIFETIME_ENERGY, "BAT_KWH");
        name(Index.DEGRADATION_METER, "DEG_BARS");
        name(Index.KCAPL_TO_BE_UPDATED, "KCAPL");
        name(Index.KCAP_INITIAL_VALUE_SET, "KCAP_SET");
        name(Index.QUICK_CHARGES, "CHG_QUICK");
        name(Index.NORMAL_CHARGES, "CHG_SLOW");
        name(Index.FULL_CHARGES, "CHG_FULL");
        name(Index.PARTIAL_CHARGES, "CHG_PART");
        name(Index.LBC_PART_NUMBER, "LBC_PN1");
        name(Index.LBC_PART_NUMBER_END, "LBC_PN2");
        name(Index.LBC_DIAGNOSTIC_VERSION, "LBC_DIAG");
        name(Index.LBC_SUPPLIER, "LBC_SUP");
        name(Index.LBC_HARDWARE, "LBC_HW1");
        name(Index.LBC_HARDWARE_END, "LBC_HW2");
        name(Index.LBC_SOFTWARE, "LBC_SW");
        name(Index.LBC_EDITION, "LBC_ED");
        name(Index.LBC_CALIBRATION, "LBC_CAL");

        //vehicle controller
        name(Index.VEHICLE_SPEED, "SPEED");
        name(Index.ACCELERATOR, "ACCEL");
        name(Index.BRAKE_PEDAL, "BRAKE");
        name(Index.KICK_DOWN, "KICK");
        name(Index.ECO_MODE, "ECO");
        name(Index.KEY_STATE, "KEY");
        name(Index.CRUISE_STATE, "CC_STATE");
        name(Index.CRUISE_SPEED, "CC_SPEED");
        name(Index.START_REFUSAL, "NO_START");
        name(Index.ODOMETER, "ODO");
        name(Index.EVC_ODOMETER, "EVC_KM");
        name(Index.SERVICE_DISTANCE, "SERV_KM");
        name(Index.SERVICE_MONTHS, "SERV_MON");
        name(Index.ENERGY_CONSUMED, "CAR_WH");
        name(Index.TRIP_ENERGY, "TRIP_WH");
        name(Index.TRIP_DISTANCE, "TRIP_KM");
        name(Index.HEATER_POWER, "HEAT_W");
        name(Index.QUICK_DROPS, "BAT_SWAPS");
        name(Index.VIN_16_TO_19, "VIN5");
        name(Index.VIN_12_TO_15, "VIN4");
        name(Index.VIN_8_TO_11, "VIN3");
        name(Index.VIN_4_TO_7, "VIN2");
        name(Index.VIN_3, "VIN1");
        name(Index.HEAT_WATER_TEMPERATURE, "WATER_T");
        name(Index.INSULATION_LEVEL, "ISO_FAIL");
        name(Index.EXTERNAL_TEMPERATURE, "EXT_T");
        name(Index.INSULATION_RESISTANCE, "ISO_R");

        //inverter and DC/DC converter
        name(Index.INVERTER_ACTIVATION, "INV_ON");
        name(Index.POWER_TRAIN_CURRENT, "MOT_A");
        name(Index.DC_HIGH_VOLTAGE, "HV_V");
        name(Index.DCDC_CURRENT, "DCDC_A");
        name(Index.DCDC_TEMPERATURE, "DCDC_T");
        name(Index.INVERTER_TEMPERATURE, "INV_T");
        name(Index.STATOR_TEMPERATURE, "STATOR_T");

        //broadcast frames
        name(Index.MOTOR_SPEED, "MOT_RPM");
        name(Index.EVSE_PILOT_CURRENT, "EVSE_A");
        name(Index.HV_BATTERY_STATUS, "HV_FAIL");
        name(Index.AVAILABLE_ENERGY, "AVAIL_KWH");
        name(Index.DASHBOARD_SOC, "DASH_SOC");
        name(Index.TIME_TO_FULL_CHARGE, "CHG_MIN");
        name(Index.RANGE, "RANGE");
        name(Index.AVERAGE_CONSUMPTION, "AVG_CONS");
        name(Index.DCDC_LOAD, "DCDC_LOAD");

        //journal, one name for the ten values of a list
        name(ofJournal(Journal.ODOMETER), "J_KM");
        name(ofJournal(Journal.END), "J_END");
        name(ofJournal(Journal.TYPE), "J_TYPE");
        name(ofJournal(Journal.SOC), "J_SOC");
        name(ofJournal(Journal.TEMPERATURE), "J_BAT_T");
        name(ofJournal(Journal.DURATION), "J_MIN");
        name(ofJournal(Journal.ENERGY_ODOMETER), "J_KWH_KM");
        name(ofJournal(Journal.BATTERY_ENERGY), "J_BAT_KWH");
        name(ofJournal(Journal.MOTOR_ENERGY), "J_MOT_KWH");
        name(ofJournal(Journal.HEATING_ENERGY), "J_HEAT_KWH");
        name(ofJournal(Journal.DCDC_ENERGY), "J_DC_KWH");
        name(REFUSALS, "J_NO_START");
    }

    //like an index, but outside of the array of MainActivity
    static int ofJournal(int list) {
        return KangooSignals.EVENT_JOURNAL + Journal.position(list, 0) - KangooSignals.EVENT_OFFSET;
    }

    private static void name(int index, String name) {
        NAMES.put(index, name);
    }


    //****************************************************************************************
    // One origin
    //****************************************************************************************

    //short, for example 7bb:2101:HV_A or calc:HV_KW
    final String label;
    //all signals that the value depends on
    final List<Integer> indices;
    private final boolean calculated;

    private SignalOrigin(String label, boolean calculated, Integer... indices) {
        this.label = label;
        this.calculated = calculated;
        this.indices = Collections.unmodifiableList(Arrays.asList(indices));
    }

    private static SignalOrigin of(int index) {
        return new SignalOrigin(label(index), false, index);
    }

    //the voltage and the shunt of a cell, which starts at 0
    static List<SignalOrigin> ofCell(int cell) {
        return Collections.unmodifiableList(Arrays.asList(
                new SignalOrigin(eventLabel(KangooSignals.EVENT_CELL_VOLTAGE + cell, "CELL_" + (cell + 1)), false),
                new SignalOrigin(eventLabel(KangooSignals.EVENT_CELL_SHUNT + cell, "SHUNT_" + (cell + 1)), false)));
    }

    private static SignalOrigin calculated(String name, Integer... indices) {
        return new SignalOrigin("calc:" + name, true, indices);
    }

    //the label, and for a calculated value one line for each source
    String details() {
        if (!calculated) return label;
        StringBuilder text = new StringBuilder(label);
        for (int index : indices) text.append("\n  ").append(label(index));
        return text.toString();
    }

    /**
     * @throws IllegalArgumentException if the index does not come from the car
     */
    static String label(int index) {
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            for (KangooSignals.FrameSignal signal : frame.signals) {
                if (signal.index == index) {
                    return frame.id.toLowerCase(Locale.US) + ":"
                            + signal.firstBit + "-" + signal.lastBit + ":" + NAMES.get(index);
                }
            }
        }
        return eventLabel(index + KangooSignals.EVENT_OFFSET, NAMES.get(index));
    }

    private static String eventLabel(int event, String name) {
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            for (KangooSignals.Signal signal : request.signals) {
                if (signal.event == event) {
                    return request.ecu.responseId.toLowerCase(Locale.US) + ":"
                            + request.data.toLowerCase(Locale.US) + ":" + name;
                }
            }
        }
        throw new IllegalArgumentException("Not from the car: event " + event);
    }


    //****************************************************************************************
    // The values on the pages, by the id of their view
    //****************************************************************************************

    private static final Map<Integer, List<SignalOrigin>> VIEWS = new HashMap<Integer, List<SignalOrigin>>();

    //In the order of the text of the view. Views with several lines have one origin for each line.
    private static void view(int id, SignalOrigin... origins) {
        VIEWS.put(id, Collections.unmodifiableList(Arrays.asList(origins)));
    }

    private static void view(int id, int... indices) {
        List<SignalOrigin> origins = new ArrayList<SignalOrigin>();
        for (int index : indices) origins.add(of(index));
        VIEWS.put(id, Collections.unmodifiableList(origins));
    }

    static {
        SignalOrigin batteryPower = calculated("HV_KW", Index.BATTERY_CURRENT, Index.SUM_OF_CELL_VOLTAGES);
        SignalOrigin motorPower = calculated("MOT_KW", Index.POWER_TRAIN_CURRENT, Index.DC_HIGH_VOLTAGE);
        SignalOrigin dcdcPower = calculated("DCDC_W", Index.DCDC_CURRENT, Index.VOLTAGE_12V_BATTERY);
        //of the battery while charging, otherwise of the motor
        SignalOrigin power = calculated("POWER", Index.POWER_TRAIN_CURRENT, Index.DC_HIGH_VOLTAGE,
                Index.BATTERY_CURRENT, Index.SUM_OF_CELL_VOLTAGES, Index.TIME_TO_FULL_CHARGE);

        //page "Driving"
        view(R.id.vel_2, Index.VEHICLE_SPEED);
        view(R.id.ponteiro_2, power);
        view(R.id.dash_2, power);
        view(R.id.inst_2, power);
        view(R.id.peak_power_2, calculated("PEAK_KW", Index.POWER_TRAIN_CURRENT, Index.DC_HIGH_VOLTAGE, Index.KEY_STATE));
        view(R.id.peak_regen_2, calculated("PEAK_REGEN", Index.POWER_TRAIN_CURRENT, Index.DC_HIGH_VOLTAGE, Index.KEY_STATE));
        view(R.id.eco_2, Index.ECO_MODE);
        view(R.id.kickdown_2, Index.KICK_DOWN);
        view(R.id.pedals_2, calculated("PEDALS", Index.BRAKE_PEDAL, Index.ACCELERATOR, Index.VEHICLE_SPEED,
                Index.POWER_TRAIN_CURRENT, Index.DC_HIGH_VOLTAGE));
        view(R.id.soc_2, Index.SOC);
        view(R.id.range_2, Index.RANGE, Index.AVAILABLE_ENERGY);
        view(R.id.cruise_2, Index.CRUISE_STATE, Index.CRUISE_SPEED);
        view(R.id.tempext_2, Index.EXTERNAL_TEMPERATURE);
        view(R.id.tempbat_2, Index.OVER_CURRENT_HEAT);
        view(R.id.rpm_2, Index.MOTOR_SPEED);
        view(R.id.avg_2, Index.AVERAGE_CONSUMPTION);
        view(R.id.batcurrent_2, Index.BATTERY_CURRENT);
        view(R.id.batpower_2, batteryPower);
        view(R.id.dccurrent_2, Index.DCDC_CURRENT);
        view(R.id.dcpower_2, dcdcPower);
        view(R.id.avgspeed_2, calculated("AVG_SPEED", Index.TRIP_DISTANCE, Index.KEY_STATE));
        view(R.id.trip_2, Index.TRIP_ENERGY, Index.TRIP_DISTANCE);
        view(R.id.tripstart_2, calculated("TRIP_START", Index.TRIP_DISTANCE));
        view(R.id.state_2, Index.KEY_STATE, Index.INVERTER_ACTIVATION, Index.TIME_TO_FULL_CHARGE, Index.START_REFUSAL);

        //page "General"
        view(R.id.odokm_1, Index.ODOMETER);
        view(R.id.range_1, Index.RANGE);
        view(R.id.vin_1, Index.VIN_16_TO_19);
        view(R.id.isolation_1, Index.INSULATION_RESISTANCE);
        view(R.id.Dcc, Index.DCDC_CURRENT);
        view(R.id.dcdcw, dcdcPower);
        view(R.id.dcdcp, Index.DCDC_LOAD);
        view(R.id.tempoutside_1, Index.EXTERNAL_TEMPERATURE);
        view(R.id.dcdctemp_1, Index.DCDC_TEMPERATURE);
        view(R.id.battemp_1, Index.OVER_CURRENT_HEAT);
        view(R.id.invtemp_1, Index.INVERTER_TEMPERATURE);
        view(R.id.motortemp_1, Index.STATOR_TEMPERATURE);
        view(R.id.watertemp_1, Index.HEAT_WATER_TEMPERATURE);
        view(R.id.battery12v_1, Index.VOLTAGE_12V_BATTERY);
        view(R.id.hvcons, calculated("AUX_KW", Index.DCDC_CURRENT, Index.VOLTAGE_12V_BATTERY, Index.HEATER_POWER));
        view(R.id.motoramp_1, motorPower);
        view(R.id.heater_1, Index.HEATER_POWER);
        view(R.id.soc_1, Index.SOC);
        view(R.id.timetofull_1, Index.TIME_TO_FULL_CHARGE);
        view(R.id.evse_1, Index.EVSE_PILOT_CURRENT);
        view(R.id.carservice_1, Index.SERVICE_DISTANCE, Index.SERVICE_MONTHS);

        //page "Battery"
        view(R.id.soc_0, Index.SOC);
        view(R.id.dashsoc_0, Index.DASHBOARD_SOC);
        view(R.id.kwhleft_0, Index.AVAILABLE_ENERGY);
        view(R.id.totalkwh_0, calculated("FULL_KWH", Index.AVAILABLE_ENERGY, Index.SOC, Index.PRESENT_FULL_CAPACITY));
        view(R.id.health_0, Index.STATE_OF_HEALTH);
        view(R.id.ah_0, Index.PRESENT_FULL_CAPACITY);
        view(R.id.batkm_0, Index.BATTERY_MILEAGE);
        view(R.id.packvoltage_0, Index.SUM_OF_CELL_VOLTAGES);
        view(R.id.cellmin_0, Index.MIN_CELL_VOLTAGE);
        view(R.id.cellmed_0, calculated("CELL_AVG", Index.SUM_OF_CELL_VOLTAGES));
        view(R.id.cellmax_0, Index.MAX_CELL_VOLTAGE);
        view(R.id.dif_0, calculated("CELL_DIF", Index.MAX_CELL_VOLTAGE, Index.MIN_CELL_VOLTAGE));
        view(R.id.jv_0, calculated("CELL_JV", Index.SUM_OF_CELL_VOLTAGES, Index.MAX_CELL_VOLTAGE));
        view(R.id.evsepilot_0, Index.EVSE_PILOT_CURRENT);
        view(R.id.maxchargingpower_0, Index.MAX_CHARGE_POWER);
        view(R.id.batcurrent_0, Index.BATTERY_CURRENT);
        view(R.id.kwbat_0, batteryPower);
        view(R.id.battempmin_0, Index.OVER_CURRENT_HEAT);
        view(R.id.battemp_0, Index.BATTERY_TEMPERATURE_1, Index.BATTERY_TEMPERATURE_2, Index.BATTERY_TEMPERATURE_3,
                Index.BATTERY_TEMPERATURE_4, Index.MIN_BATTERY_TEMPERATURE);
        view(R.id.maxinputpower_0, Index.INPUT_POSSIBLE_POWER);
        view(R.id.maxoutputpower_0, Index.OUTPUT_POSSIBLE_POWER);
        view(R.id.totcharged_0, of(Index.LIFETIME_ENERGY), calculated("LIFE_AVG", Index.ENERGY_CONSUMED, Index.ODOMETER));
        view(R.id.bat_data_0, Index.INTERNAL_RESISTANCE, Index.DEGRADATION_CAPACITY, Index.DEGRADATION_RESISTANCE,
                Index.NORMAL_CHARGES, Index.QUICK_CHARGES, Index.FULL_CHARGES, Index.PARTIAL_CHARGES,
                Index.INSULATION_RESISTANCE);
        view(R.id.hvbatfail_0, Index.INSULATION_LEVEL, Index.HV_BATTERY_STATUS);
        view(R.id.quickdrops_0, Index.QUICK_DROPS);
        view(R.id.lbc_0, Index.LBC_PART_NUMBER, Index.LBC_PART_NUMBER_END, Index.LBC_DIAGNOSTIC_VERSION,
                Index.LBC_SUPPLIER, Index.LBC_HARDWARE, Index.LBC_HARDWARE_END, Index.LBC_SOFTWARE, Index.LBC_EDITION,
                Index.LBC_CALIBRATION);
        view(R.id.capacitymeter_0, Index.DEGRADATION_METER);
        view(R.id.kcapl_0, Index.KCAPL_TO_BE_UPDATED);

        //page "Journal"
        view(R.id.journal_odometer, calculated("J_ODO", ofJournal(Journal.ODOMETER), Index.EVC_ODOMETER, Index.ODOMETER));
        view(R.id.journal_type, ofJournal(Journal.TYPE));
        view(R.id.journal_duration, ofJournal(Journal.DURATION));
        view(R.id.journal_soc, ofJournal(Journal.SOC));
        view(R.id.journal_temperature, ofJournal(Journal.TEMPERATURE));
        view(R.id.journal_end, ofJournal(Journal.END));
        view(R.id.journal_distance, calculated("J_DIST", ofJournal(Journal.ODOMETER)));
        view(R.id.journal_battery, calculated("J_BAT_DIF", ofJournal(Journal.BATTERY_ENERGY), ofJournal(Journal.ENERGY_ODOMETER)));
        view(R.id.journal_motor, calculated("J_MOT_DIF", ofJournal(Journal.MOTOR_ENERGY), ofJournal(Journal.ENERGY_ODOMETER)));
        view(R.id.journal_heating, calculated("J_HEAT_DIF", ofJournal(Journal.HEATING_ENERGY), ofJournal(Journal.ENERGY_ODOMETER)));
        view(R.id.journal_dcdc, calculated("J_DC_DIF", ofJournal(Journal.DCDC_ENERGY), ofJournal(Journal.ENERGY_ODOMETER)));
        view(R.id.journal_consumption, calculated("J_CONS", ofJournal(Journal.BATTERY_ENERGY), ofJournal(Journal.ODOMETER)));
        view(R.id.journal_refusal, REFUSALS);

        //page "Cells", the bars have ofCell()
        view(R.id.battery_information, Index.SOC, Index.DASHBOARD_SOC, Index.STATE_OF_HEALTH, Index.PRESENT_FULL_CAPACITY,
                Index.BATTERY_MILEAGE, Index.LIFETIME_ENERGY, Index.ODOMETER);
        view(R.id.cell_information, of(Index.MIN_CELL_VOLTAGE), calculated("CELL_AVG", Index.SUM_OF_CELL_VOLTAGES),
                of(Index.MAX_CELL_VOLTAGE), calculated("CELL_DIF", Index.MAX_CELL_VOLTAGE, Index.MIN_CELL_VOLTAGE));
    }

    /**
     * The origins of what the view shows
     *
     * @param line          the tapped line of the text, starts at 0
     * @param lines         number of lines of the text
     * @param rangeAsEnergy the page "Driving" shows the available energy in place of the range
     */
    static List<SignalOrigin> ofLine(int id, int line, int lines, boolean rangeAsEnergy) {
        List<SignalOrigin> origins = ofView(id);
        if (id == R.id.range_2) return origins.subList(rangeAsEnergy ? 1 : 0, rangeAsEnergy ? 2 : 1);
        //one origin for each line, otherwise the lines have several ones
        if (lines > 1 && lines == origins.size()) return origins.subList(line, line + 1);
        return origins;
    }

    //empty if the view shows no value of the car
    static List<SignalOrigin> ofView(int id) {
        List<SignalOrigin> origins = VIEWS.get(id);
        return origins == null ? Collections.<SignalOrigin>emptyList() : origins;
    }

    //every view that has an origin
    static List<Integer> views() {
        return new ArrayList<Integer>(VIEWS.keySet());
    }
}
