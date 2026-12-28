package pt.alexmol.fluencezespy;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;

import pt.alexmol.fluencezespy.KangooSignals.Index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DriveStatisticsTest {

    private static final double DELTA = 1e-6;
    private static final long START = 1790000000L;

    private final int[] values = new int[200];
    private final KangooValues car = new KangooValues(values);

    @Before
    public void setUp() {
        Arrays.fill(values, KangooValues.UNKNOWN);
        values[Index.DC_HIGH_VOLTAGE] = 400 * 32;
    }

    private void set(int index, int value, long second) {
        values[index] = value;
        DriveStatistics.update(values, index, (START + second) * 1000L);
    }

    //kW, at 400 V
    private void power(double kilowatts) {
        set(Index.POWER_TRAIN_CURRENT, (int) (kilowatts * 1000.0 / 400.0 * 16.0), 0);
    }

    @Test
    public void calculatesTheAverageSpeed() {
        set(Index.KEY_STATE, 1, 0);
        set(Index.TRIP_DISTANCE, 1000000, 5);
        assertTrue(Double.isNaN(car.averageSpeed()));
        set(Index.TRIP_DISTANCE, 1010000, 5 + 60);
        assertEquals(60.0, car.averageSpeed(), DELTA);
        //one minute at standstill
        set(Index.TRIP_DISTANCE, 1010000, 5 + 120);
        assertEquals(30.0, car.averageSpeed(), DELTA);

        //stays when the key is off, until the next drive
        set(Index.KEY_STATE, 0, 130);
        set(Index.TRIP_DISTANCE, 1010000, 140);
        assertEquals(30.0, car.averageSpeed(), DELTA);
        set(Index.KEY_STATE, 1, 150);
        assertTrue(Double.isNaN(car.averageSpeed()));
        set(Index.TRIP_DISTANCE, 1010000, 160);
        set(Index.TRIP_DISTANCE, 1012000, 170);
        assertEquals(72.0, car.averageSpeed(), DELTA);
    }

    @Test
    public void startsANewDriveAfterAGap() {
        set(Index.KEY_STATE, 1, 0);
        set(Index.TRIP_DISTANCE, 1000000, 0);
        set(Index.TRIP_DISTANCE, 1010000, 60);
        set(Index.TRIP_DISTANCE, 1500000, 60 + DriveStatistics.MAX_GAP + 1);
        assertTrue(Double.isNaN(car.averageSpeed()));
        set(Index.TRIP_DISTANCE, 1510000, 60 + DriveStatistics.MAX_GAP + 61);
        assertEquals(60.0, car.averageSpeed(), DELTA);
    }

    @Test
    public void startsAgainWhenTheTripIsReset() {
        set(Index.KEY_STATE, 1, 0);
        set(Index.TRIP_DISTANCE, 1000000, 0);
        assertEquals(0L, car.tripStart());
        set(Index.TRIP_DISTANCE, 1010000, 60);
        set(Index.TRIP_DISTANCE, 0, 70);
        assertTrue(Double.isNaN(car.averageSpeed()));
        assertEquals((START + 70) * 1000L, car.tripStart());
        set(Index.TRIP_DISTANCE, 10000, 130);
        assertEquals(60.0, car.averageSpeed(), DELTA);
        assertEquals((START + 70) * 1000L, car.tripStart());
        //the trip was reset without the app
        set(Index.TRIP_DISTANCE, 9000, 140);
        assertEquals(0L, car.tripStart());
    }

    @Test
    public void forgetsTheCruiseSpeedWhenTheKeyIsSwitchedOff() {
        set(Index.KEY_STATE, 1, 0);
        set(Index.CRUISE_SPEED, 50, 1);
        set(Index.CRUISE_STATE, 5, 1);
        assertEquals("Cruise control (standby)", car.cruiseText(false));
        set(Index.CRUISE_STATE, 4, 2);
        assertEquals("Cruise control 50 km/h", car.cruiseText(false));
        set(Index.CRUISE_STATE, 5, 3);
        set(Index.KEY_STATE, 1, 4);
        assertEquals("Cruise control 50 km/h (standby)", car.cruiseText(false));

        //the car still reports the old speed after the key was off
        set(Index.KEY_STATE, 0, 10);
        set(Index.KEY_STATE, 1, 20);
        set(Index.CRUISE_STATE, 5, 21);
        assertEquals("Cruise control (standby)", car.cruiseText(false));
        set(Index.CRUISE_STATE, 1, 22);
        assertEquals("Speed limiter 50 km/h", car.cruiseText(false));
    }

    @Test
    public void keepsTheHighestPowersOfADrive() {
        power(50.0);
        assertEquals(0.0, car.maxTractionPower(), DELTA);

        set(Index.KEY_STATE, 1, 0);
        power(20.0);
        power(30.0);
        power(10.0);
        power(-5.0);
        power(-12.0);
        power(-1.0);
        assertEquals(30.0, car.maxTractionPower(), DELTA);
        assertEquals(12.0, car.maxRegeneration(), DELTA);
        //not plausible
        power(300.0);
        assertEquals(30.0, car.maxTractionPower(), DELTA);

        set(Index.KEY_STATE, 0, 10);
        assertEquals(30.0, car.maxTractionPower(), DELTA);
        set(Index.KEY_STATE, 1, 20);
        assertEquals(0.0, car.maxTractionPower(), DELTA);
        assertEquals(0.0, car.maxRegeneration(), DELTA);
    }

    @Test
    public void comparesTheTwoOdometers() {
        assertEquals(0, car.odometerOffset());
        set(Index.ODOMETER, 45678, 0);
        set(Index.EVC_ODOMETER, 45720, 5);
        assertEquals(42, car.odometerOffset());

        //one of them has already counted the next kilometre
        set(Index.EVC_ODOMETER, 45721, 10);
        assertEquals(42, car.odometerOffset());
        set(Index.ODOMETER, 45679, 60);
        set(Index.EVC_ODOMETER, 45720, 61);
        assertEquals(42, car.odometerOffset());

        //another instrument cluster
        set(Index.ODOMETER, 45800, 120);
        set(Index.EVC_ODOMETER, 45721, 121);
        assertEquals(-79, car.odometerOffset());
    }

    @Test
    public void comparesOnlyOdometersOfTheSameTime() {
        //stored, but not read since the update of the app
        values[Index.ODOMETER] = 45720;
        set(Index.EVC_ODOMETER, 45720, 0);
        assertEquals(KangooValues.UNKNOWN, values[Index.ODOMETER_OFFSET]);
        //the cluster has stopped answering
        set(Index.ODOMETER, 45678, 0);
        set(Index.EVC_ODOMETER, 45760, DriveStatistics.MAX_ODOMETER_AGE + 1);
        assertEquals(KangooValues.UNKNOWN, values[Index.ODOMETER_OFFSET]);
        //no valid value
        set(Index.ODOMETER, 0, 100);
        set(Index.EVC_ODOMETER, 45760, 101);
        assertEquals(KangooValues.UNKNOWN, values[Index.ODOMETER_OFFSET]);
        set(Index.ODOMETER, 45718, 110);
        set(Index.EVC_ODOMETER, 0xFFFFFF, 111);
        assertEquals(KangooValues.UNKNOWN, values[Index.ODOMETER_OFFSET]);
        set(Index.EVC_ODOMETER, 45760, 112);
        assertEquals(42, car.odometerOffset());
    }

    //version 0.1.0 had another counter there
    @Test
    public void forgetsAnOdometerWithoutTime() {
        values[Index.ODOMETER] = 45678;
        DriveStatistics.removeOldOdometer(values);
        assertEquals(KangooValues.UNKNOWN, values[Index.ODOMETER]);

        set(Index.ODOMETER, 45678, 0);
        DriveStatistics.removeOldOdometer(values);
        assertEquals(45678, values[Index.ODOMETER]);
    }
}
