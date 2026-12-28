package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** All values are invented. */
public class JournalTest {

    private final int[] raw = Journal.empty();
    private final Journal journal = new Journal(raw);

    //the last values of the list, the newest one at the end
    private void put(int list, int... values) {
        for (int i = 0; i < values.length; i++) {
            raw[Journal.position(list, Journal.CHARGES - values.length + i)] = values[i];
        }
    }

    //two charges with 20 km between them
    private void putDrive() {
        put(Journal.ODOMETER, 45600, 45620);
        put(Journal.ENERGY_ODOMETER, 45600, 45620);
        put(Journal.BATTERY_ENERGY, 1000, 1360);
        put(Journal.MOTOR_ENERGY, 800, 1090);
        put(Journal.HEATING_ENERGY, 100, 140);
        put(Journal.DCDC_ENERGY, 50, 80);
    }

    @Test
    public void newestChargeIsTheFirstRow() {
        put(Journal.ODOMETER, 45600, 45620);
        put(Journal.TYPE, 1, 0);
        put(Journal.END, 3, 0);
        put(Journal.SOC, 300, 490);
        put(Journal.TEMPERATURE, 38, 54);
        put(Journal.DURATION, 65, 9);
        assertEquals(45620.0, journal.odometer(0), 0.0);
        assertEquals("Slow", journal.type(0));
        assertEquals("Normal", journal.end(0));
        assertFalse(journal.isInterrupted(0));
        assertEquals(98.0, journal.soc(0), 1e-9);
        assertEquals(14.0, journal.temperature(0), 0.0);
        assertEquals("0:09", journal.duration(0));

        assertEquals("Quick", journal.type(1));
        assertEquals("Failure", journal.end(1));
        assertTrue(journal.isInterrupted(1));
        assertEquals(-2.0, journal.temperature(1), 0.0);
        assertEquals("1:05", journal.duration(1));
        assertFalse(journal.hasCharge(2));
    }

    @Test
    public void withoutDataThereIsNothing() {
        for (int row = 0; row < Journal.CHARGES; row++) {
            assertFalse(journal.hasCharge(row));
            assertFalse(journal.hasDrive(row));
        }
        assertEquals("-", journal.type(0));
        assertEquals("-", journal.end(0));
        assertEquals("-", journal.duration(0));
        assertTrue(Double.isNaN(journal.soc(0)));
        assertTrue(Double.isNaN(journal.temperature(0)));
        assertEquals(Collections.emptyList(), journal.refusals());
    }

    @Test
    public void showsTheKilometresOfTheDashboard() {
        putDrive();
        assertEquals(45620.0, journal.dashboardOdometer(0), 0.0);
        Journal shifted = new Journal(raw, 42);
        assertEquals(45578.0, shifted.dashboardOdometer(0), 0.0);
        assertEquals(45558.0, shifted.dashboardOdometer(1), 0.0);
        assertTrue(Double.isNaN(shifted.dashboardOdometer(2)));
        //the rest does not depend on it
        assertEquals(20.0, shifted.distance(0), 0.0);
        assertEquals(18.0, shifted.consumption(0), 1e-9);
        //a cluster with fewer km than the car had
        assertTrue(Double.isNaN(new Journal(raw, 50000).dashboardOdometer(0)));
        assertTrue(new Journal(raw, 50000).hasCharge(0));
    }

    @Test
    public void leavesOutWhatCannotBeRight() {
        put(Journal.ODOMETER, 0, 0xFFFFFF, 45620);
        put(Journal.SOC, 0xFFFF);
        put(Journal.TEMPERATURE, 0xFF);
        put(Journal.DURATION, 0xFFFF);
        put(Journal.TYPE, 3);
        assertTrue(journal.hasCharge(0));
        assertFalse(journal.hasCharge(1));
        assertFalse(journal.hasCharge(2));
        assertFalse(journal.hasDrive(0));
        assertTrue(Double.isNaN(journal.soc(0)));
        assertTrue(Double.isNaN(journal.temperature(0)));
        assertEquals("-", journal.duration(0));
        assertEquals("-", journal.type(0));
    }

    @Test
    public void energiesAreDifferences() {
        putDrive();
        assertTrue(journal.hasDrive(0));
        assertFalse(journal.hasDrive(1));
        assertEquals(20.0, journal.distance(0), 0.0);
        assertEquals(3.6, journal.energy(Journal.BATTERY_ENERGY, 0), 1e-9);
        assertEquals(2.9, journal.energy(Journal.MOTOR_ENERGY, 0), 1e-9);
        assertEquals(0.4, journal.energy(Journal.HEATING_ENERGY, 0), 1e-9);
        assertEquals(0.3, journal.energy(Journal.DCDC_ENERGY, 0), 1e-9);
        assertEquals(18.0, journal.consumption(0), 1e-9);
    }

    private void assertUnknownEnergies() {
        assertEquals(20.0, journal.distance(0), 0.0);
        for (int list = Journal.BATTERY_ENERGY; list <= Journal.DCDC_ENERGY; list++) {
            assertTrue(Double.isNaN(journal.energy(list, 0)));
        }
        assertTrue(Double.isNaN(journal.consumption(0)));
    }

    @Test
    public void noEnergiesAfterAResetOfTheCounters() {
        putDrive();
        put(Journal.HEATING_ENERGY, 100, 20);
        assertUnknownEnergies();
        //too little for 20 km, so the counter must have started again
        putDrive();
        put(Journal.BATTERY_ENERGY, 1000, 1090);
        assertUnknownEnergies();
    }

    @Test
    public void noEnergiesOfAnotherCharge() {
        putDrive();
        put(Journal.ENERGY_ODOMETER, 45580, 45600);
        assertUnknownEnergies();
    }

    @Test
    public void severalChargesAtOnePlace() {
        putDrive();
        put(Journal.ODOMETER, 45620, 45620);
        put(Journal.ENERGY_ODOMETER, 45620, 45620);
        //the counter of the battery went back a little
        put(Journal.BATTERY_ENERGY, 1000, 999);
        assertEquals(0.0, journal.distance(0), 0.0);
        assertEquals("0.0", KangooValues.text(journal.energy(Journal.BATTERY_ENERGY, 0), 1, "").replace(',', '.'));
        assertTrue(Double.isNaN(journal.consumption(0)));
    }

    @Test
    public void noAverageOfAFewKilometres() {
        putDrive();
        put(Journal.ODOMETER, 45616, 45620);
        put(Journal.ENERGY_ODOMETER, 45616, 45620);
        assertEquals(3.6, journal.energy(Journal.BATTERY_ENERGY, 0), 1e-9);
        assertTrue(Double.isNaN(journal.consumption(0)));
    }

    @Test
    public void newestRefusalIsTheFirst() {
        int[] reasons = {0, 4, 0, 7, 1};
        System.arraycopy(reasons, 0, raw, Journal.FIRST_REFUSAL, reasons.length);
        assertEquals(Arrays.asList("Charging cable plugged in", "Selector lever not in P"), journal.refusals());
    }
}
