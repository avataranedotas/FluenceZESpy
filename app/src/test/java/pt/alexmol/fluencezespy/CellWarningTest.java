package pt.alexmol.fluencezespy;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import static pt.alexmol.fluencezespy.CellWarning.Kind.DIFFERENCE;
import static pt.alexmol.fluencezespy.CellWarning.Kind.LOW_CELL;

public class CellWarningTest {

    private static final List<CellWarning.Kind> NOTHING = Collections.emptyList();

    private final CellWarning warning = new CellWarning();
    private long time = 1000;

    @Before
    public void setUp() {
        warning.setLimits(3200, 120);
    }

    //one measurement per second
    private List<CellWarning.Kind> drive(int highest, int lowest) {
        time += 1000;
        return warning.update(highest, lowest, true, time);
    }

    private void trigger() {
        for (int i = 0; i < 3; i++) drive(3250, 3190);
    }

    @Test
    public void warnsAfterThreeMeasurements() {
        assertEquals(NOTHING, drive(3250, 3200));
        assertTrue(warning.isUrgent());
        assertEquals(NOTHING, drive(3250, 3190));
        assertFalse(warning.isActive(LOW_CELL));
        assertEquals(Collections.singletonList(LOW_CELL), drive(3250, 3195));
        assertTrue(warning.isActive(LOW_CELL));
        assertTrue(warning.isVisible(LOW_CELL, time));
        assertEquals(3190, warning.worst(LOW_CELL));
        assertFalse(warning.isActive(DIFFERENCE));
        assertEquals(NOTHING, drive(3250, 3195));
    }

    @Test
    public void shortLoadDoesNotWarn() {
        for (int i = 0; i < 10; i++) {
            assertEquals(NOTHING, drive(3250, 3190));
            assertEquals(NOTHING, drive(3250, 3190));
            assertEquals(NOTHING, drive(3300, 3201));
            assertFalse(warning.isUrgent());
        }
    }

    @Test
    public void warnsOfTheDifference() {
        drive(3900, 3780);
        drive(3900, 3770);
        assertEquals(Collections.singletonList(DIFFERENCE), drive(3900, 3780));
        assertEquals(130, warning.worst(DIFFERENCE));
        drive(3900, 3799);
        assertTrue(warning.isActive(DIFFERENCE));
        drive(3900, 3800);
        assertFalse(warning.isActive(DIFFERENCE));
    }

    @Test
    public void bothAtOnce() {
        drive(3400, 3190);
        drive(3400, 3190);
        assertEquals(2, drive(3400, 3190).size());
    }

    @Test
    public void onlyWhileMoving() {
        for (int i = 0; i < 5; i++) assertEquals(NOTHING, warning.update(3400, 3100, false, time += 1000));
        //also not in the middle
        drive(3400, 3100);
        drive(3400, 3100);
        warning.update(3400, 3100, false, time += 1000);
        assertEquals(NOTHING, drive(3400, 3100));
        assertFalse(warning.isActive(LOW_CELL));
    }

    @Test
    public void endsAfterRecoveryAlsoAtStandstill() {
        trigger();
        time += 20000;
        drive(3300, 3249);
        assertTrue(warning.isActive(LOW_CELL));
        warning.update(3300, 3250, false, time);
        assertFalse(warning.isActive(LOW_CELL));
        assertFalse(warning.isVisible(LOW_CELL, time));
    }

    @Test
    public void staysVisibleForTenSeconds() {
        trigger();
        long start = time;
        drive(3700, 3690);
        assertFalse(warning.isActive(LOW_CELL));
        assertTrue(warning.isVisible(LOW_CELL, start + 9999));
        assertFalse(warning.isVisible(LOW_CELL, start + 10000));
    }

    @Test
    public void announcesAtMostEveryTwoMinutes() {
        trigger();
        long announced = time;
        drive(3700, 3690);
        drive(3250, 3190);
        drive(3250, 3190);
        assertEquals(NOTHING, drive(3250, 3190));
        assertTrue(warning.isActive(LOW_CELL));

        drive(3700, 3690);
        time = announced + 120000;
        drive(3250, 3190);
        drive(3250, 3190);
        assertEquals(Collections.singletonList(LOW_CELL), drive(3250, 3190));
    }

    @Test
    public void closedUntilTheNextWarning() {
        trigger();
        warning.close();
        drive(3250, 3180);
        assertFalse(warning.isVisible(LOW_CELL, time));
        assertTrue(warning.isActive(LOW_CELL));
        drive(3700, 3690);
        drive(3250, 3195);
        drive(3250, 3195);
        drive(3250, 3195);
        assertTrue(warning.isVisible(LOW_CELL, time));
        //not the one of the closed warning
        assertEquals(3195, warning.worst(LOW_CELL));
    }

    @Test
    public void newWarningAfterALongTimeHasItsOwnWorstValue() {
        warning.setLimits(3200, CellWarning.OFF);
        for (int i = 0; i < 3; i++) drive(3250, 3100);
        drive(3700, 3690);
        time += 60000;
        trigger();
        assertEquals(3190, warning.worst(LOW_CELL));
    }

    @Test
    public void implausibleValuesChangeNothing() {
        int unknown = KangooValues.UNKNOWN;
        drive(3250, 3190);
        drive(3250, 3190);
        assertEquals(NOTHING, drive(unknown, unknown));
        assertEquals(NOTHING, drive(3250, 0));
        assertEquals(NOTHING, drive(unknown, 3190));
        assertEquals(NOTHING, drive(3190, 3250));
        assertFalse(warning.isActive(LOW_CELL));
        assertEquals(1, drive(3250, 3190).size());
    }

    @Test
    public void offByDefault() {
        CellWarning off = new CellWarning();
        assertFalse(off.isOn());
        for (int i = 0; i < 5; i++) assertEquals(NOTHING, off.update(3700, 3000, true, i * 1000));
        assertTrue(warning.isOn());
    }

    @Test
    public void newLimitAndEndOfTheDriveStartAgain() {
        trigger();
        warning.setLimits(3200, 120);
        assertTrue(warning.isActive(LOW_CELL));
        warning.setLimits(3150, 120);
        assertFalse(warning.isActive(LOW_CELL));
        assertFalse(warning.isVisible(LOW_CELL, time));

        warning.setLimits(3200, 120);
        trigger();
        warning.reset();
        assertFalse(warning.isActive(LOW_CELL));
        assertFalse(warning.isVisible(LOW_CELL, time));
        assertFalse(warning.isUrgent());
    }

    @Test
    public void texts() {
        assertEquals("3.28 V", CellWarning.text(LOW_CELL, 3289, Locale.US));
        assertEquals("3,20 V", CellWarning.text(LOW_CELL, 3200, Locale.GERMANY));
        assertEquals("134 mV", CellWarning.text(DIFFERENCE, 134, Locale.US));
        assertEquals("Warnung. Zellspannung niedrig: 3,28 Volt.", CellWarning.speech(LOW_CELL, 3284, true, false));
        assertEquals("Test. Warning. Low cell voltage: 3.28 volts.", CellWarning.speech(LOW_CELL, 3284, false, true));
        assertEquals("Warnung. Zelldifferenz: 134 Millivolt.", CellWarning.speech(DIFFERENCE, 134, true, false));
        assertEquals("Warning. Cell difference: 134 millivolts.", CellWarning.speech(DIFFERENCE, 134, false, false));
    }

    @Test
    public void slidersReachTheirDefaults() {
        assertEquals(0, (CellWarning.DEFAULT_VOLTAGE - CellWarning.LOWEST_VOLTAGE) % CellWarning.VOLTAGE_STEP);
        assertEquals(0, (CellWarning.DEFAULT_DIFFERENCE - CellWarning.LOWEST_DIFFERENCE) % CellWarning.DIFFERENCE_STEP);
    }

    //the tests run with the debug version
    @Test
    public void debugVersionWarnsInNormalDriving() {
        warning.setLimits(3800, 20);
        drive(3790, 3770);
        drive(3790, 3770);
        assertEquals(Arrays.asList(LOW_CELL, DIFFERENCE), drive(3790, 3770));
        drive(3861, 3850);
        assertFalse(warning.isActive(LOW_CELL));
        assertTrue(warning.isActive(DIFFERENCE));
        drive(3860, 3850);
        assertFalse(warning.isActive(DIFFERENCE));
    }

    @Test
    public void limitsStayInTheRangeOfTheSliders() {
        warning.setLimits(5000, 5);
        assertEquals(CellWarning.HIGHEST_VOLTAGE, warning.limit(LOW_CELL));
        assertEquals(CellWarning.LOWEST_DIFFERENCE, warning.limit(DIFFERENCE));
        warning.setLimits(CellWarning.OFF, CellWarning.OFF);
        assertFalse(warning.isOn());
    }

    //CellAlarm takes both from one answer
    @Test
    public void highestCellComesBeforeTheLowest() {
        int highest = -1;
        int lowest = -1;
        List<KangooSignals.Signal> signals = KangooSignals.CELL_LIMITS.signals;
        for (int i = 0; i < signals.size(); i++) {
            int index = signals.get(i).event - KangooSignals.EVENT_OFFSET;
            if (index == KangooSignals.Index.MAX_CELL_VOLTAGE) highest = i;
            if (index == KangooSignals.Index.MIN_CELL_VOLTAGE) lowest = i;
        }
        assertTrue(highest >= 0 && highest < lowest);
        assertTrue(KangooSignals.REQUESTS.contains(KangooSignals.CELL_LIMITS));
    }

    //the drive goes on with a weak cell, although the announcement before was too recent for another one
    @Test
    public void makesUpForTheAnnouncement() {
        trigger();
        long announced = time;
        drive(3700, 3690);
        trigger();
        assertTrue(warning.isActive(LOW_CELL));
        time = announced + 118000;
        assertEquals(NOTHING, drive(3250, 3190));
        //not at standstill
        time = announced + 120000;
        assertEquals(NOTHING, warning.update(3250, 3190, false, time));
        assertEquals(Collections.singletonList(LOW_CELL), drive(3250, 3190));
        assertEquals(NOTHING, drive(3250, 3190));
    }

    @Test
    public void doesNotMakeUpForAWarningThatIsOverOrClosed() {
        trigger();
        long announced = time;
        drive(3700, 3690);
        trigger();
        drive(3700, 3690);
        time = announced + 120000;
        assertEquals(NOTHING, drive(3700, 3690));

        trigger();
        announced = time;
        drive(3700, 3690);
        trigger();
        warning.close();
        time = announced + 120000;
        assertEquals(NOTHING, drive(3250, 3190));
    }
}
