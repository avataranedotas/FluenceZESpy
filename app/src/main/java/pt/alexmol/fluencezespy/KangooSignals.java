package pt.alexmol.fluencezespy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What the app reads from the Kangoo ZE (22 kWh): requests, broadcast frames and their signals.
 * This is the table of docs/signals-kangoo.md, which also has the scaling, the sources and the open
 * points. The values are published unscaled.
 */
final class KangooSignals {

    //the poll task publishes the value of an index as the event with this number added
    static final int EVENT_OFFSET = 100;
    //events of cell 0, the voltages in mV and the shunts (1 = active)
    static final int EVENT_CELL_VOLTAGE = 501;
    static final int EVENT_CELL_SHUNT = 601;
    static final int CELLS = 96;

    /**
     * Positions in MainActivity.valoresmemorizados. The comments give the unit of the raw value.
     */
    static final class Index {

        //battery
        static final int BATTERY_TEMPERATURE_1 = 1;             //degC
        static final int BATTERY_TEMPERATURE_2 = 2;             //degC
        static final int BATTERY_TEMPERATURE_3 = 3;             //degC
        static final int BATTERY_TEMPERATURE_4 = 4;             //degC
        static final int INPUT_POSSIBLE_POWER = 10;             //0.01 kW
        static final int OUTPUT_POSSIBLE_POWER = 11;            //0.01 kW
        static final int SUM_OF_CELL_VOLTAGES = 12;             //0.01 V
        static final int BATTERY_CURRENT = 13;                  //mA, sign inverted
        static final int VOLTAGE_12V_BATTERY = 14;              //mV
        static final int SOC = 15;                              //0.0001 %
        static final int PRESENT_FULL_CAPACITY = 16;            //0.0001 Ah
        static final int MIN_BATTERY_TEMPERATURE = 17;          //degC
        static final int STATE_OF_HEALTH = 18;                  //0.5 %
        static final int LIFETIME_ENERGY = 20;                  //kWh
        static final int INTERNAL_RESISTANCE = 23;              //mOhm
        static final int MAX_CHARGE_POWER = 25;                 //0.1 kW
        static final int QUICK_CHARGES = 26;
        static final int NORMAL_CHARGES = 29;
        static final int FULL_CHARGES = 30;
        static final int MAX_CELL_VOLTAGE = 36;                 //mV
        static final int MIN_CELL_VOLTAGE = 37;                 //mV
        static final int PARTIAL_CHARGES = 39;
        static final int OVER_CURRENT_HEAT = 40;                //0.1 degC, shown as battery temperature (D6)
        static final int DEGRADATION_CAPACITY = 91;             //0.01 %
        static final int DEGRADATION_RESISTANCE = 92;           //0.01 %
        static final int LBC_PART_NUMBER = 107;                 //4 characters
        static final int LBC_PART_NUMBER_END = 108;             //1 character
        static final int LBC_DIAGNOSTIC_VERSION = 109;
        static final int LBC_SUPPLIER = 110;                    //3 characters
        static final int LBC_HARDWARE = 111;                    //2 characters
        static final int LBC_HARDWARE_END = 112;                //3 characters
        static final int LBC_SOFTWARE = 113;
        static final int LBC_EDITION = 114;
        static final int LBC_CALIBRATION = 115;
        static final int DEGRADATION_METER = 116;               //0.01 %
        static final int KCAPL_TO_BE_UPDATED = 117;             //0.01 %
        static final int BATTERY_MILEAGE = 129;                 //km
        static final int KCAP_INITIAL_VALUE_SET = 131;          //KCAPM * 2 + KCAPL, 1 = done

        //vehicle controller
        static final int INSULATION_RESISTANCE = 38;            //100 Ohm
        static final int HEAT_WATER_TEMPERATURE = 51;           //degC + 40
        static final int ENERGY_CONSUMED = 59;                  //Wh
        static final int EXTERNAL_TEMPERATURE = 65;             //degC + 40
        static final int VIN_16_TO_19 = 79;                     //4 characters: bytes 16 to 19 of 2181
        static final int VIN_12_TO_15 = 80;
        static final int VIN_8_TO_11 = 81;
        static final int VIN_4_TO_7 = 82;
        static final int VIN_3 = 83;                            //1 character, the first one of the VIN
        static final int INSULATION_LEVEL = 93;                 //0 = no failure, 1, 2 = failure level, 3 = unavailable
        static final int QUICK_DROPS = 98;
        static final int HEATER_POWER = 103;                    //25 W
        static final int TRIP_ENERGY = 106;                     //Wh
        static final int TRIP_DISTANCE = 122;                   //0.0001 km (D8)
        static final int VEHICLE_SPEED = 123;                   //0.01 km/h
        static final int KEY_STATE = 125;                       //1 = key on
        static final int ECO_MODE = 126;                        //1 = selected
        static final int KICK_DOWN = 127;                       //1 = kick down
        static final int CRUISE_SPEED = 128;                    //km/h, set by the driver
        static final int CRUISE_STATE = 130;                    //see KangooValues.cruiseState()
        static final int START_REFUSAL = 132;                   //see KangooValues.startRefusal()
        static final int ODOMETER = 19;                         //km, of the vehicle (D1), not of the battery

        //inverter and DC/DC converter
        static final int DCDC_TEMPERATURE = 60;                 //1/64 degC
        static final int INVERTER_TEMPERATURE = 61;             //1/64 degC
        static final int POWER_TRAIN_CURRENT = 67;              //1/16 A
        static final int DCDC_CURRENT = 84;                     //1/64 A
        static final int STATOR_TEMPERATURE = 97;               //1/64 degC
        static final int DC_HIGH_VOLTAGE = 99;                  //1/32 V
        static final int INVERTER_ACTIVATION = 194;             //1 = on

        //broadcast frames
        static final int EVSE_PILOT_CURRENT = 6;                //A
        static final int AVAILABLE_ENERGY = 31;                 //0.1 kWh
        static final int DASHBOARD_SOC = 32;                    //%
        static final int RANGE = 33;                            //km
        static final int TIME_TO_FULL_CHARGE = 34;              //min, see isCharging()
        static final int AVERAGE_CONSUMPTION = 35;              //0.1 kWh/100 km
        static final int MOTOR_SPEED = 78;                      //10 rpm
        static final int DCDC_LOAD = 85;                        //1/2.55 %
        static final int HV_BATTERY_STATUS = 87;                //2 = failure

        //not from the car: written by DriveStatistics, kept while the app is closed
        static final int MAX_REGENERATION = 183;                //0.1 kW, highest of this drive
        static final int MAX_TRACTION_POWER = 185;              //0.1 kW, highest of this drive
        static final int DRIVE_START = 187;                     //s since 1970, unknown if the key is off
        static final int DRIVE_LAST_UPDATE = 188;               //s since 1970
        static final int AVERAGE_SPEED = 189;                   //0.1 km/h, of this or the last drive
        static final int DRIVE_START_DISTANCE = 190;            //TRIP_DISTANCE at DRIVE_START
        static final int LAST_TRIP_DISTANCE = 191;              //TRIP_DISTANCE of the previous update
        static final int TRIP_START = 192;                      //s since 1970, when the trip was reset
        static final int CRUISE_SPEED_SET = 193;                //1 = CRUISE_SPEED was used in this drive

        //not from the car: what the page "Driving" shows as range, set by MainActivity
        static final int RANGE_DISPLAY = 195;

        private Index() {
        }
    }

    enum Ecu {
        LBC("79B", "7BB"),  //battery controller
        EVC("7E4", "7EC"),  //vehicle controller
        PEB("75A", "77E");  //inverter and DC/DC converter

        final String requestId;
        final String responseId;

        Ecu(String requestId, String responseId) {
            this.requestId = requestId;
            this.responseId = responseId;
        }
    }

    //how often something is read
    enum Cycle { ALWAYS, SECOND, FIVE_SECONDS, TEN_SECONDS, MINUTE }

    interface Publisher {
        void publish(int event, int value);
    }

    //a field of a response, see UdsResponse
    static final class Signal {
        final int event;
        final int firstByte;
        final int bitOffset;
        final int bitCount;
        private final boolean signed;
        private final boolean inverted;

        private Signal(int event, int firstByte, int bitOffset, int bitCount, boolean signed, boolean inverted) {
            this.event = event;
            this.firstByte = firstByte;
            this.bitOffset = bitOffset;
            this.bitCount = bitCount;
            this.signed = signed;
            this.inverted = inverted;
        }

        private int decode(UdsResponse response) {
            long value = signed ? response.signed(firstByte, bitOffset, bitCount)
                    : response.unsigned(firstByte, bitOffset, bitCount);
            return (int) (inverted ? -value : value);
        }
    }

    static final class Request {
        final Ecu ecu;
        final String data;      //service and identifier
        final int minLength;    //bytes of the response
        final Cycle cycle;
        final List<Signal> signals;

        private Request(Ecu ecu, String data, int minLength, Cycle cycle, Signal... signals) {
            this.ecu = ecu;
            this.data = data;
            this.minLength = minLength;
            this.cycle = cycle;
            this.signals = Collections.unmodifiableList(Arrays.asList(signals));
        }

        //number of CAN frames of the shortest valid response: 6 bytes in the first one, then 7 each
        int minFrames() {
            return minLength <= 7 ? 1 : 1 + minLength / 7;
        }

        //Publishes all signals. Returns false and publishes nothing if this is not a valid response.
        boolean decode(String frames, Publisher publisher) {
            UdsResponse response = UdsResponse.parse(frames, data, minLength);
            if (response == null) return false;
            for (Signal signal : signals) publisher.publish(signal.event, signal.decode(response));
            return true;
        }
    }

    //A field of a broadcast frame. The bits count from the start of the frame, both are included.
    static final class FrameSignal {
        final int index;
        final int firstBit;
        final int lastBit;
        private final int minValid;
        private final int maxValid;

        private FrameSignal(int index, int firstBit, int lastBit, int minValid, int maxValid) {
            this.index = index;
            this.firstBit = firstBit;
            this.lastBit = lastBit;
            this.minValid = minValid;
            this.maxValid = maxValid;
        }

        private FrameSignal(int index, int firstBit, int lastBit) {
            this(index, firstBit, lastBit, 0, Integer.MAX_VALUE);
        }

        boolean isValid(long value) {
            return value >= minValid && value <= maxValid;
        }
    }

    static final class Frame {
        final String id;
        final int minBytes;
        final int periodMillis;     //half of the time to wait for the frame
        final Cycle cycle;
        final List<FrameSignal> signals;

        private Frame(String id, int minBytes, int periodMillis, Cycle cycle, FrameSignal... signals) {
            this.id = id;
            this.minBytes = minBytes;
            this.periodMillis = periodMillis;
            this.cycle = cycle;
            this.signals = Collections.unmodifiableList(Arrays.asList(signals));
        }
    }

    private static Signal unsigned(int index, int firstByte, int bitCount) {
        return new Signal(index + EVENT_OFFSET, firstByte, 0, bitCount, false, false);
    }

    private static Signal signed(int index, int firstByte, int bitCount) {
        return new Signal(index + EVENT_OFFSET, firstByte, 0, bitCount, true, false);
    }

    private static Signal bits(int index, int firstByte, int bitOffset, int bitCount) {
        return new Signal(index + EVENT_OFFSET, firstByte, bitOffset, bitCount, false, false);
    }

    private static Signal[] cellVoltages(int firstCell, int count) {
        Signal[] signals = new Signal[count];
        for (int i = 0; i < count; i++) {
            signals[i] = new Signal(EVENT_CELL_VOLTAGE + firstCell + i, 3 + 2 * i, 0, 16, false, false);
        }
        return signals;
    }

    //the low half of each byte has the shunts of four cells
    private static Signal[] cellShunts() {
        Signal[] signals = new Signal[CELLS];
        for (int i = 0; i < CELLS; i++) {
            signals[i] = new Signal(EVENT_CELL_SHUNT + i, 3 + i / 4, 4 + i % 4, 1, false, false);
        }
        return signals;
    }


    //****************************************************************************************
    // Requests, in the order in which they are sent
    //****************************************************************************************

    static final Request BATTERY_MAIN = new Request(Ecu.LBC, "2101", 53, Cycle.SECOND,
            new Signal(Index.BATTERY_CURRENT + EVENT_OFFSET, 9, 0, 32, true, true),
            unsigned(Index.INPUT_POSSIBLE_POWER, 25, 16),
            unsigned(Index.OUTPUT_POSSIBLE_POWER, 27, 16),
            unsigned(Index.SUM_OF_CELL_VOLTAGES, 29, 16),
            unsigned(Index.VOLTAGE_12V_BATTERY, 31, 16),
            unsigned(Index.INTERNAL_RESISTANCE, 35, 16),
            signed(Index.SOC, 39, 32),
            signed(Index.PRESENT_FULL_CAPACITY, 43, 32),
            unsigned(Index.MAX_CHARGE_POWER, 49, 16));

    //these four are also read between the others, see BTELMAsyncTask.refreshSpeed()
    static final Request SPEED = new Request(Ecu.EVC, "222050", 5, Cycle.ALWAYS, unsigned(Index.VEHICLE_SPEED, 4, 16));
    static final Request KICK_DOWN = new Request(Ecu.EVC, "222C2C", 4, Cycle.ALWAYS, bits(Index.KICK_DOWN, 4, 7, 1));
    //stays on during a kick down, unlike 223446
    static final Request ECO_MODE = new Request(Ecu.EVC, "223452", 4, Cycle.SECOND, bits(Index.ECO_MODE, 4, 7, 1));
    static final Request POWER_TRAIN_CURRENT = new Request(Ecu.PEB, "22301D", 5, Cycle.ALWAYS,
            signed(Index.POWER_TRAIN_CURRENT, 4, 16));

    static final List<Request> REQUESTS = createRequests();

    //Only sent while the traffic is logged, to settle open points of docs/signals-kangoo.md (D9, D10, D13).
    static final List<Request> LOGGED_ONLY = Collections.unmodifiableList(Arrays.asList(
            new Request(Ecu.EVC, "22202E", 5, Cycle.FIVE_SECONDS),      //accelerator pedal position
            new Request(Ecu.EVC, "223446", 4, Cycle.FIVE_SECONDS),      //eco mode request, off during a kick down
            new Request(Ecu.EVC, "223375", 8, Cycle.MINUTE)));          //the last five reasons of a refused start

    private static List<Request> createRequests() {

        List<Request> list = new ArrayList<Request>();

        list.add(SPEED);
        list.add(KICK_DOWN);
        list.add(new Request(Ecu.PEB, "22301C", 4, Cycle.ALWAYS, bits(Index.INVERTER_ACTIVATION, 4, 7, 1)));
        list.add(POWER_TRAIN_CURRENT);
        list.add(new Request(Ecu.PEB, "22300E", 5, Cycle.ALWAYS, signed(Index.DC_HIGH_VOLTAGE, 4, 16)));

        list.add(new Request(Ecu.EVC, "22200E", 4, Cycle.SECOND, bits(Index.KEY_STATE, 4, 7, 1)));
        list.add(ECO_MODE);
        //cruise control and speed limiter
        list.add(new Request(Ecu.EVC, "22204C", 4, Cycle.SECOND, bits(Index.CRUISE_STATE, 4, 5, 3)));
        list.add(new Request(Ecu.EVC, "222035", 4, Cycle.SECOND, unsigned(Index.CRUISE_SPEED, 4, 8)));
        list.add(BATTERY_MAIN);
        //right after the sum of the cell voltages, as they are compared and change with the load
        list.add(new Request(Ecu.LBC, "2103", 35, Cycle.SECOND,
                signed(Index.OVER_CURRENT_HEAT, 7, 16),
                unsigned(Index.MAX_CELL_VOLTAGE, 13, 16),
                unsigned(Index.MIN_CELL_VOLTAGE, 15, 16)));

        list.add(new Request(Ecu.EVC, "22332C", 4, Cycle.FIVE_SECONDS, bits(Index.START_REFUSAL, 4, 5, 3)));

        list.add(new Request(Ecu.EVC, "222006", 6, Cycle.TEN_SECONDS, unsigned(Index.ODOMETER, 4, 24)));
        list.add(new Request(Ecu.EVC, "2233DC", 6, Cycle.TEN_SECONDS, unsigned(Index.ENERGY_CONSUMED, 4, 24)));
        list.add(new Request(Ecu.EVC, "2233DD", 6, Cycle.TEN_SECONDS, unsigned(Index.TRIP_ENERGY, 4, 24)));
        list.add(new Request(Ecu.EVC, "2233DE", 7, Cycle.TEN_SECONDS, signed(Index.TRIP_DISTANCE, 4, 32)));
        list.add(new Request(Ecu.EVC, "223347", 4, Cycle.TEN_SECONDS, unsigned(Index.HEATER_POWER, 4, 8)));
        list.add(new Request(Ecu.PEB, "223013", 5, Cycle.TEN_SECONDS, signed(Index.DCDC_CURRENT, 4, 16)));
        list.add(new Request(Ecu.EVC, "22336C", 5, Cycle.TEN_SECONDS, unsigned(Index.QUICK_DROPS, 4, 16)));

        list.add(new Request(Ecu.LBC, "2104", 16, Cycle.MINUTE,
                signed(Index.BATTERY_TEMPERATURE_1, 5, 8),
                signed(Index.BATTERY_TEMPERATURE_2, 8, 8),
                signed(Index.BATTERY_TEMPERATURE_3, 11, 8),
                signed(Index.BATTERY_TEMPERATURE_4, 14, 8),
                signed(Index.MIN_BATTERY_TEMPERATURE, 15, 8)));
        list.add(new Request(Ecu.LBC, "2161", 24, Cycle.MINUTE,
                unsigned(Index.DEGRADATION_RESISTANCE, 3, 16),
                unsigned(Index.DEGRADATION_CAPACITY, 5, 16),
                unsigned(Index.STATE_OF_HEALTH, 11, 8),
                signed(Index.BATTERY_MILEAGE, 12, 32),
                signed(Index.LIFETIME_ENERGY, 16, 32),
                unsigned(Index.DEGRADATION_METER, 20, 16),
                unsigned(Index.KCAPL_TO_BE_UPDATED, 22, 16),
                bits(Index.KCAP_INITIAL_VALUE_SET, 24, 0, 2)));
        list.add(new Request(Ecu.LBC, "2166", 10, Cycle.MINUTE,
                unsigned(Index.QUICK_CHARGES, 3, 16),
                unsigned(Index.NORMAL_CHARGES, 5, 16),
                unsigned(Index.FULL_CHARGES, 7, 16),
                unsigned(Index.PARTIAL_CHARGES, 9, 16)));
        list.add(new Request(Ecu.LBC, "2141", 126, Cycle.MINUTE, cellVoltages(0, 62)));
        list.add(new Request(Ecu.LBC, "2142", 74, Cycle.MINUTE, cellVoltages(62, 34)));
        list.add(new Request(Ecu.LBC, "2107", 26, Cycle.MINUTE, cellShunts()));
        list.add(new Request(Ecu.LBC, "2180", 26, Cycle.MINUTE,
                unsigned(Index.LBC_PART_NUMBER, 3, 32),
                unsigned(Index.LBC_PART_NUMBER_END, 7, 8),
                unsigned(Index.LBC_DIAGNOSTIC_VERSION, 8, 8),
                unsigned(Index.LBC_SUPPLIER, 9, 24),
                unsigned(Index.LBC_HARDWARE, 12, 16),
                unsigned(Index.LBC_HARDWARE_END, 14, 24),
                unsigned(Index.LBC_SOFTWARE, 17, 16),
                unsigned(Index.LBC_EDITION, 19, 16),
                unsigned(Index.LBC_CALIBRATION, 21, 16)));
        list.add(new Request(Ecu.EVC, "2181", 21, Cycle.MINUTE,
                unsigned(Index.VIN_16_TO_19, 16, 32),
                unsigned(Index.VIN_12_TO_15, 12, 32),
                unsigned(Index.VIN_8_TO_11, 8, 32),
                unsigned(Index.VIN_4_TO_7, 4, 32),
                unsigned(Index.VIN_3, 3, 8)));
        list.add(new Request(Ecu.EVC, "223307", 4, Cycle.MINUTE, unsigned(Index.HEAT_WATER_TEMPERATURE, 4, 8)));
        list.add(new Request(Ecu.EVC, "22330C", 4, Cycle.MINUTE, bits(Index.INSULATION_LEVEL, 4, 6, 2)));
        list.add(new Request(Ecu.EVC, "2233B1", 4, Cycle.MINUTE, unsigned(Index.EXTERNAL_TEMPERATURE, 4, 8)));
        list.add(new Request(Ecu.EVC, "2233EE", 5, Cycle.MINUTE, unsigned(Index.INSULATION_RESISTANCE, 4, 16)));
        list.add(new Request(Ecu.PEB, "223018", 5, Cycle.MINUTE, signed(Index.DCDC_TEMPERATURE, 4, 16)));
        list.add(new Request(Ecu.PEB, "22302B", 5, Cycle.MINUTE, signed(Index.INVERTER_TEMPERATURE, 4, 16)));
        list.add(new Request(Ecu.PEB, "22302C", 5, Cycle.MINUTE, signed(Index.STATOR_TEMPERATURE, 4, 16)));

        return Collections.unmodifiableList(list);
    }


    //****************************************************************************************
    // Broadcast frames
    //****************************************************************************************

    //these two also tell whether the CAN bus is active
    static final Frame MOTOR = new Frame("1F8", 7, 100, Cycle.ALWAYS,
            new FrameSignal(Index.MOTOR_SPEED, 40, 50));
    static final Frame CHARGER = new Frame("42E", 8, 100, Cycle.TEN_SECONDS,
            new FrameSignal(Index.EVSE_PILOT_CURRENT, 38, 43),
            new FrameSignal(Index.HV_BATTERY_STATUS, 18, 19));

    static final Frame ENERGY = new Frame("427", 8, 100, Cycle.FIVE_SECONDS,
            new FrameSignal(Index.AVAILABLE_ENERGY, 48, 57, 1, 300));
    static final Frame DASHBOARD = new Frame("654", 8, 500, Cycle.FIVE_SECONDS,
            new FrameSignal(Index.DASHBOARD_SOC, 25, 31, 0, 126),
            //also published above 900, otherwise the last time would stay after the end of charging
            new FrameSignal(Index.TIME_TO_FULL_CHARGE, 32, 41),
            new FrameSignal(Index.RANGE, 42, 51, 0, 1022),
            new FrameSignal(Index.AVERAGE_CONSUMPTION, 52, 61, 0, 899));
    static final Frame DCDC = new Frame("1FD", 8, 100, Cycle.FIVE_SECONDS,
            new FrameSignal(Index.DCDC_LOAD, 0, 7, 0, 254));

    static final List<Frame> FRAMES = Collections.unmodifiableList(
            Arrays.asList(MOTOR, CHARGER, ENERGY, DASHBOARD, DCDC));

    //the car is charging if there is a valid time to full charge
    static boolean isCharging(int timeToFullCharge) {
        return timeToFullCharge >= 1 && timeToFullCharge <= 900;
    }

    private KangooSignals() {
    }
}
