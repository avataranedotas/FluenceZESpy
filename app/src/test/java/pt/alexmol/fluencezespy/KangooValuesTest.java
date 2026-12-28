package pt.alexmol.fluencezespy;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Locale;

import pt.alexmol.fluencezespy.KangooSignals.Index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The expected numbers are calculated by hand from docs/signals-kangoo.md.
 */
public class KangooValuesTest {

    private static final double DELTA = 1e-6;

    private final int[] raw = new int[200];
    private final KangooValues car = new KangooValues(raw);

    @Before
    public void allUnknown() {
        Arrays.fill(raw, KangooValues.UNKNOWN);
        Locale.setDefault(Locale.US);
    }

    private static void assertUnknown(double value) {
        assertTrue("" + value, Double.isNaN(value));
    }

    @Test
    public void unknownValuesStayUnknown() {
        assertUnknown(car.soc());
        assertUnknown(car.packVoltage());
        assertUnknown(car.batteryPower());
        assertUnknown(car.tractionPower());
        assertUnknown(car.currentPower());
        assertUnknown(car.auxiliaryPower());
        assertUnknown(car.meanCell());
        assertUnknown(car.cellDifference());
        assertUnknown(car.judgementVoltage());
        assertUnknown(car.estimatedFullEnergy());
        assertUnknown(car.batteryTemperature());
        assertUnknown(car.externalTemperature());
        assertUnknown(car.speed());
        assertUnknown(car.odometer());
        assertUnknown(car.batteryMileage());
        assertUnknown(car.tripDistance());
        assertUnknown(car.lifetimeConsumption());
        assertUnknown(car.averageSpeed());
        assertEquals(0L, car.tripStart());
        assertUnknown(car.evseCurrent());
        assertUnknown(car.range());
        assertFalse(car.isCharging());
        assertFalse(car.isBatteryFailure());
        assertEquals("-", car.quickDrops());
        assertEquals("-", car.count(Index.INTERNAL_RESISTANCE, "mOhm"));
        assertEquals("-", car.characters(Index.VIN_16_TO_19, 4));
        assertEquals("-", KangooValues.text(Double.NaN, 2, "V"));
        for (int unit = 0; unit < 7; unit++) {
            assertEquals("-", KangooValues.consumptionText(Double.NaN, unit, 1));
        }
    }

    @Test
    public void scalesTheBattery() {
        raw[Index.SOC] = 723456;
        raw[Index.STATE_OF_HEALTH] = 170;
        raw[Index.PRESENT_FULL_CAPACITY] = 600000;
        raw[Index.AVAILABLE_ENERGY] = 157;
        assertEquals(72.3456, car.soc(), DELTA);
        assertEquals(85.0, car.stateOfHealth(), DELTA);
        assertEquals(60.0, car.capacity(), DELTA);
        assertEquals(15.7, car.availableEnergy(), DELTA);
        assertEquals(21.701389, car.estimatedFullEnergy(), DELTA);
        //60 Ah * 322 V
        raw[Index.SOC] = 250000;
        assertTrue(car.isEstimatedFromCapacity());
        assertEquals(19.32, car.estimatedFullEnergy(), DELTA);
    }

    @Test
    public void calculatesThePower() {
        //9.2 A into the battery at 380 V
        raw[Index.BATTERY_CURRENT] = -9200;
        raw[Index.SUM_OF_CELL_VOLTAGES] = 38000;
        assertEquals(-3.496, car.batteryPower(), DELTA);
        //80 A at 375 V
        raw[Index.POWER_TRAIN_CURRENT] = 1280;
        raw[Index.DC_HIGH_VOLTAGE] = 12000;
        assertEquals(30.0, car.tractionPower(), DELTA);
        raw[Index.POWER_TRAIN_CURRENT] = -640;
        assertEquals(-15.0, car.tractionPower(), DELTA);

        assertEquals(-15.0, car.currentPower(), DELTA);
        raw[Index.TIME_TO_FULL_CHARGE] = 900;
        assertEquals(-3.496, car.currentPower(), DELTA);
        raw[Index.TIME_TO_FULL_CHARGE] = 1023;
        assertEquals(-15.0, car.currentPower(), DELTA);
    }

    @Test
    public void calculatesTheAuxiliaries() {
        //25 A at 14 V, 10 % losses; 48 * 25 W
        raw[Index.DCDC_CURRENT] = 1600;
        raw[Index.VOLTAGE_12V_BATTERY] = 14000;
        raw[Index.HEATER_POWER] = 48;
        raw[Index.DCDC_LOAD] = 51;
        assertEquals(350.0, car.dcdcOutputPower(), DELTA);
        assertEquals(0.385, car.dcdcInputPower(), DELTA);
        assertEquals(1.2, car.heaterPower(), DELTA);
        assertEquals(1.585, car.auxiliaryPower(), DELTA);
        assertEquals(20.0, car.dcdcLoad(), DELTA);
        raw[Index.HEATER_POWER] = 255;
        assertUnknown(car.heaterPower());
    }

    @Test
    public void rejectsImplausiblePower() {
        raw[Index.MAX_CHARGE_POWER] = 36;
        assertEquals(3.6, car.maxChargePower(), DELTA);
        raw[Index.MAX_CHARGE_POWER] = 1000;
        assertEquals(100.0, car.maxChargePower(), DELTA);
        raw[Index.MAX_CHARGE_POWER] = 32768;
        assertUnknown(car.maxChargePower());

        raw[Index.INPUT_POSSIBLE_POWER] = 2200;
        raw[Index.OUTPUT_POSSIBLE_POWER] = 6500;
        assertEquals(22.0, car.inputPossiblePower(), DELTA);
        assertEquals(65.0, car.outputPossiblePower(), DELTA);
        raw[Index.INPUT_POSSIBLE_POWER] = 10001;
        raw[Index.OUTPUT_POSSIBLE_POWER] = 65535;
        assertUnknown(car.inputPossiblePower());
        assertUnknown(car.outputPossiblePower());
    }

    @Test
    public void rejectsImplausibleVoltages() {
        raw[Index.SUM_OF_CELL_VOLTAGES] = 19999;
        assertUnknown(car.packVoltage());
        raw[Index.SUM_OF_CELL_VOLTAGES] = 20000;
        assertEquals(200.0, car.packVoltage(), DELTA);
        raw[Index.SUM_OF_CELL_VOLTAGES] = 42000;
        assertEquals(420.0, car.packVoltage(), DELTA);
        raw[Index.SUM_OF_CELL_VOLTAGES] = 42001;
        assertUnknown(car.packVoltage());

        assertFalse(KangooValues.isCellVoltage(999));
        assertTrue(KangooValues.isCellVoltage(1000));
        assertTrue(KangooValues.isCellVoltage(4500));
        assertFalse(KangooValues.isCellVoltage(4501));
        assertFalse(KangooValues.isCellVoltage((short) 0xFFFF));
    }

    @Test
    public void scalesTemperaturesAndRejectsImplausibleOnes() {
        raw[Index.OVER_CURRENT_HEAT] = 214;
        assertEquals(21.4, car.batteryTemperature(), DELTA);
        raw[Index.OVER_CURRENT_HEAT] = 1001;
        assertUnknown(car.batteryTemperature());
        raw[Index.BATTERY_TEMPERATURE_1] = -40;
        assertEquals(-40.0, car.batterySensor(Index.BATTERY_TEMPERATURE_1), DELTA);
        raw[Index.BATTERY_TEMPERATURE_1] = -41;
        assertUnknown(car.batterySensor(Index.BATTERY_TEMPERATURE_1));

        raw[Index.DCDC_TEMPERATURE] = 2624;
        raw[Index.INVERTER_TEMPERATURE] = -640;
        raw[Index.STATOR_TEMPERATURE] = 6400;
        assertEquals(41.0, car.dcdcTemperature(), DELTA);
        assertEquals(-10.0, car.inverterTemperature(), DELTA);
        assertEquals(100.0, car.statorTemperature(), DELTA);
        raw[Index.STATOR_TEMPERATURE] = 9600;
        assertEquals(150.0, car.statorTemperature(), DELTA);     //too hot, but must be shown
        raw[Index.STATOR_TEMPERATURE] = 16001;
        assertUnknown(car.statorTemperature());

        raw[Index.EXTERNAL_TEMPERATURE] = 58;
        raw[Index.HEAT_WATER_TEMPERATURE] = 75;
        assertEquals(18.0, car.externalTemperature(), DELTA);
        assertEquals(35.0, car.heatWaterTemperature(), DELTA);
        raw[Index.EXTERNAL_TEMPERATURE] = 255;
        assertUnknown(car.externalTemperature());
        //not measured yet, not -40 degC
        raw[Index.EXTERNAL_TEMPERATURE] = 0;
        raw[Index.HEAT_WATER_TEMPERATURE] = 0;
        assertUnknown(car.externalTemperature());
        assertUnknown(car.heatWaterTemperature());
        raw[Index.EXTERNAL_TEMPERATURE] = 1;
        assertEquals(-39.0, car.externalTemperature(), DELTA);
    }

    @Test
    public void rejectsImplausibleDistances() {
        //the old limit of 16 bits is gone
        raw[Index.ODOMETER] = 123456;
        assertEquals(123456.0, car.odometer(), DELTA);
        for (int km : new int[]{0, -1, 1000000}) {
            raw[Index.ODOMETER] = km;
            assertUnknown(car.odometer());
        }
        raw[Index.BATTERY_MILEAGE] = 45650;
        assertEquals(45650.0, car.batteryMileage(), DELTA);
        raw[Index.BATTERY_MILEAGE] = -1;
        assertUnknown(car.batteryMileage());
    }

    @Test
    public void calculatesTheConsumption() {
        //7500 kWh in 50000 km
        raw[Index.ENERGY_CONSUMED] = 7500000;
        raw[Index.ODOMETER] = 50000;
        assertEquals(15.0, car.lifetimeConsumption(), DELTA);
        raw[Index.ODOMETER] = 0;
        assertUnknown(car.lifetimeConsumption());

        raw[Index.VEHICLE_SPEED] = 65535;
        assertUnknown(car.speed());
    }

    @Test
    public void readsTheRange() {
        raw[Index.RANGE] = 98;
        assertEquals(98.0, car.range(), DELTA);
        raw[Index.RANGE] = 9;
        assertUnknown(car.range());
    }

    @Test
    public void convertsTheConsumption() {
        assertEquals("16.0", KangooValues.consumptionText(16.0, KangooValues.KWH_PER_100_KM, 1));
        assertEquals("25.75", KangooValues.consumptionText(16.0, KangooValues.KWH_PER_100_MILES, 2));
        assertEquals("160", KangooValues.consumptionText(16.0, KangooValues.WH_PER_KM, 1));
        assertEquals("257", KangooValues.consumptionText(16.0, KangooValues.WH_PER_MILE, 1));
        assertEquals("131", KangooValues.consumptionText(16.0, KangooValues.MPGE, 1));
        assertEquals("6.25", KangooValues.consumptionText(16.0, KangooValues.KM_PER_KWH, 2));
        assertEquals("3.88", KangooValues.consumptionText(16.0, KangooValues.MILES_PER_KWH, 2));
        assertEquals("99.99", KangooValues.consumptionText(5000.0, KangooValues.KWH_PER_100_KM, 2));
        assertEquals("999", KangooValues.consumptionText(0.0, KangooValues.MPGE, 2));
    }

    @Test
    public void calculatesTheCells() {
        raw[Index.MAX_CELL_VOLTAGE] = 3700;
        raw[Index.MIN_CELL_VOLTAGE] = 3650;
        raw[Index.SUM_OF_CELL_VOLTAGES] = 35328;
        assertEquals(50.0, car.cellDifference(), DELTA);
        assertEquals(3.68, car.meanCell(), DELTA);
        //the formula of the original app: (2.5 * 353.28 - 0.144 * 3700) / 96
        assertEquals(3.65, car.judgementVoltage(), DELTA);
        raw[Index.MIN_CELL_VOLTAGE] = 0;
        assertUnknown(car.cellDifference());
    }

    @Test
    public void marksLowCells() {
        assertEquals(3800.0, KangooValues.meanOfCells(new short[]{3790, 3810, Short.MAX_VALUE, 0}), DELTA);
        assertUnknown(KangooValues.meanOfCells(new short[]{Short.MAX_VALUE}));

        assertFalse(KangooValues.isLowCell(3771, 3800.0));
        assertTrue(KangooValues.isLowCell(3770, 3800.0));
        assertFalse(KangooValues.isLowCell(3000, 3010.0));
        assertTrue(KangooValues.isLowCell(2999, 3010.0));
        assertFalse(KangooValues.isLowCell(Short.MAX_VALUE, 3800.0));
        assertFalse(KangooValues.isLowCell(0, 3800.0));
    }

    @Test
    public void knowsWhetherTheCarIsActive() {
        assertTrue(car.isActive());
        raw[Index.KEY_STATE] = 1;
        assertTrue(car.isActive());
        raw[Index.KEY_STATE] = 0;
        assertFalse(car.isActive());
        raw[Index.TIME_TO_FULL_CHARGE] = 1;
        assertTrue(car.isActive());
        //more than 900 minutes left
        raw[Index.TIME_TO_FULL_CHARGE] = 950;
        assertFalse(car.isActive());
        raw[Index.EVSE_PILOT_CURRENT] = 6;
        assertTrue(car.isActive());
        raw[Index.EVSE_PILOT_CURRENT] = 0;
        assertFalse(car.isActive());
    }

    @Test
    public void readsStatesAndTexts() {
        raw[Index.INSULATION_LEVEL] = 2;
        assertEquals(2, car.insulationFailureLevel());
        raw[Index.INSULATION_LEVEL] = 3;
        assertEquals(KangooValues.UNKNOWN, car.insulationFailureLevel());
        raw[Index.INSULATION_RESISTANCE] = 5000;
        assertEquals(0.5, car.insulationResistance(), DELTA);

        raw[Index.VIN_16_TO_19] = 0x35363738;
        assertEquals("5678", car.characters(Index.VIN_16_TO_19, 4));
        raw[Index.LBC_SUPPLIER] = 0x410053;
        assertEquals("A?S", car.characters(Index.LBC_SUPPLIER, 3));
        raw[Index.QUICK_DROPS] = 16383;
        assertEquals("0", car.quickDrops());
        //the first battery counts as well
        raw[Index.QUICK_DROPS] = 0;
        assertEquals("0", car.quickDrops());
        raw[Index.QUICK_DROPS] = 1;
        assertEquals("0", car.quickDrops());
        raw[Index.QUICK_DROPS] = 3;
        assertEquals("2", car.quickDrops());

        assertEquals("100km", KangooValues.distanceText(100.0, 0, false));
        assertEquals("62mi", KangooValues.distanceText(100.0, 0, true));
    }

    @Test
    public void cruiseControlAndSpeedLimiter() {
        assertEquals("", car.cruiseText(false));
        raw[Index.CRUISE_STATE] = 4;
        raw[Index.CRUISE_SPEED] = 90;
        raw[Index.CRUISE_SPEED_SET] = 1;
        assertEquals("", car.cruiseText(false));        //the key is off
        raw[Index.KEY_STATE] = 1;
        assertEquals("Cruise control 90 km/h", car.cruiseText(false));
        assertEquals("Cruise control 56 mph", car.cruiseText(true));
        raw[Index.CRUISE_STATE] = 5;
        assertEquals("Cruise control 90 km/h (standby)", car.cruiseText(false));
        raw[Index.CRUISE_SPEED] = 0;
        assertEquals("Cruise control (standby)", car.cruiseText(false));
        raw[Index.CRUISE_STATE] = 1;
        raw[Index.CRUISE_SPEED] = 50;
        assertEquals("Speed limiter 50 km/h", car.cruiseText(false));
        assertEquals(KangooValues.Cruise.ACTIVE, car.cruiseState());
        raw[Index.CRUISE_SPEED] = 255;
        assertEquals("Speed limiter", car.cruiseText(false));
        raw[Index.CRUISE_STATE] = 3;
        assertEquals("Speed limiter: failure", car.cruiseText(false));
        raw[Index.CRUISE_STATE] = 6;
        assertEquals("Cruise control: failure", car.cruiseText(false));
        for (int off : new int[]{0, 7, KangooValues.UNKNOWN}) {
            raw[Index.CRUISE_STATE] = off;
            assertEquals("", car.cruiseText(false));
        }
    }

    @Test
    public void showsWhyTheStartWasRefused() {
        assertEquals("", car.startRefusal());
        raw[Index.START_REFUSAL] = 1;
        assertEquals("", car.startRefusal());           //the key is off
        raw[Index.KEY_STATE] = 1;
        assertEquals("charging cable plugged in", car.startRefusal());
        raw[Index.START_REFUSAL] = 4;
        assertEquals("selector lever not in P", car.startRefusal());
        raw[Index.START_REFUSAL] = 0;
        assertEquals("", car.startRefusal());
        raw[Index.START_REFUSAL] = 4;
        raw[Index.INVERTER_ACTIVATION] = 1;
        assertEquals("", car.startRefusal());           //ready to drive
    }

    @Test
    public void acceleratorNeedsTheKeyAndAPlausibleValue() {
        int[] raw = new int[200];
        Arrays.fill(raw, KangooValues.UNKNOWN);
        KangooValues car = new KangooValues(raw);
        raw[Index.KEY_STATE] = 1;
        assertEquals(Double.NaN, car.accelerator(), 0.0);
        raw[Index.ACCELERATOR] = 0;
        assertEquals(0.0, car.accelerator(), 0.001);
        raw[Index.ACCELERATOR] = 1000;
        assertEquals(100.0, car.accelerator(), 0.001);
        raw[Index.ACCELERATOR] = 65535;
        assertEquals(Double.NaN, car.accelerator(), 0.0);
        raw[Index.ACCELERATOR] = 500;
        raw[Index.KEY_STATE] = 0;
        assertEquals(Double.NaN, car.accelerator(), 0.0);
    }

    @Test
    public void brakeIsOnlyPressedOrReleased() {
        int[] raw = new int[200];
        Arrays.fill(raw, KangooValues.UNKNOWN);
        KangooValues car = new KangooValues(raw);
        raw[Index.KEY_STATE] = 1;
        assertEquals(KangooValues.Brake.UNKNOWN, car.brake());
        raw[Index.BRAKE_PEDAL] = 1;
        assertEquals(KangooValues.Brake.RELEASED, car.brake());
        raw[Index.BRAKE_PEDAL] = 2;
        assertEquals(KangooValues.Brake.PRESSED, car.brake());
        raw[Index.BRAKE_PEDAL] = 4;
        assertEquals(KangooValues.Brake.PRESSED, car.brake());
        raw[Index.BRAKE_PEDAL] = 0;
        assertEquals(KangooValues.Brake.UNKNOWN, car.brake());
        //without the key the switches have been wrong
        raw[Index.BRAKE_PEDAL] = 2;
        raw[Index.KEY_STATE] = 0;
        assertEquals(KangooValues.Brake.UNKNOWN, car.brake());
    }

    @Test
    public void coastingNeedsSpeedAndNearlyNoPower() {
        int[] raw = new int[200];
        Arrays.fill(raw, KangooValues.UNKNOWN);
        KangooValues car = new KangooValues(raw);
        assertFalse(car.isCoasting());
        raw[Index.KEY_STATE] = 1;
        raw[Index.VEHICLE_SPEED] = 3000;
        raw[Index.DC_HIGH_VOLTAGE] = 400 * 32;
        assertFalse(car.isCoasting());                  //power unknown
        raw[Index.POWER_TRAIN_CURRENT] = 2 * 16;        //0.8 kW
        assertTrue(car.isCoasting());                   //also if the brake is unknown
        raw[Index.POWER_TRAIN_CURRENT] = -2 * 16;
        assertTrue(car.isCoasting());
        raw[Index.POWER_TRAIN_CURRENT] = 3 * 16;        //1.2 kW
        assertFalse(car.isCoasting());
        raw[Index.POWER_TRAIN_CURRENT] = -10 * 16;      //regeneration without a pedal
        assertFalse(car.isCoasting());
        raw[Index.POWER_TRAIN_CURRENT] = 0;
        raw[Index.BRAKE_PEDAL] = 4;
        assertFalse(car.isCoasting());
        raw[Index.BRAKE_PEDAL] = 1;
        assertTrue(car.isCoasting());
        raw[Index.VEHICLE_SPEED] = 200;                 //nearly standing
        assertFalse(car.isCoasting());
        raw[Index.VEHICLE_SPEED] = 3000;
        raw[Index.KEY_STATE] = 0;
        assertFalse(car.isCoasting());
    }

    @Test
    public void onlyMovesWithAPlausibleSpeed() {
        assertTrue(KangooValues.isMoving(1));
        assertTrue(KangooValues.isMoving(20000));
        for (int speed : new int[]{0, -1, 20001, 0xFFFF, KangooValues.UNKNOWN}) assertFalse(KangooValues.isMoving(speed));
    }
}
