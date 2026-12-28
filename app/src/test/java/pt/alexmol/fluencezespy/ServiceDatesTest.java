package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ServiceDatesTest {

    private static final LocalDate SERVICE = LocalDate.of(2027, 3, 15);

    private static ServiceDates dates(LocalDate service, int odometer, YearMonth inspection) {
        ServiceDates dates = new ServiceDates();
        dates.service = service;
        dates.serviceOdometer = odometer;
        dates.inspection = inspection;
        return dates;
    }

    private static String text(ServiceDates.Due due) {
        return due == null ? "none" : due.level + " " + due.text;
    }

    private static String service(ServiceDates dates, LocalDate today, double odometer) {
        return text(dates.service(today, odometer, false));
    }

    @Test
    public void nothingIsShownIfNothingIsSet() {
        ServiceDates dates = dates(null, 0, null);
        assertNull(dates.service(SERVICE, 45678.0, false));
        assertNull(dates.inspection(SERVICE));
        assertTrue(dates.reminders(SERVICE, 45678.0, false).isEmpty());
        assertNull(dates.nextChange(SERVICE));
    }

    @Test
    public void serviceDateGetsNear() {
        ServiceDates dates = dates(SERVICE, 0, null);
        assertEquals("NORMAL 15 Mar 2027", service(dates, SERVICE.minusDays(29), Double.NaN));
        assertEquals("SOON in 4 weeks", service(dates, SERVICE.minusDays(28), Double.NaN));
        assertEquals("SOON in 3 weeks", service(dates, SERVICE.minusDays(27), Double.NaN));
        assertEquals("SOON in 2 weeks", service(dates, SERVICE.minusDays(14), Double.NaN));
        assertEquals("SOON in 13 days", service(dates, SERVICE.minusDays(13), Double.NaN));
        assertEquals("SOON tomorrow", service(dates, SERVICE.minusDays(1), Double.NaN));
        assertEquals("SOON today", service(dates, SERVICE, Double.NaN));
        assertEquals("OVERDUE overdue since 15 Mar", service(dates, SERVICE.plusDays(1), Double.NaN));
        assertEquals("OVERDUE overdue since 15 Mar 2027", service(dates, SERVICE.plusYears(1), Double.NaN));
    }

    @Test
    public void serviceDistanceGetsNear() {
        ServiceDates dates = dates(null, 50000, null);
        assertEquals("NORMAL at 50000 km", service(dates, SERVICE, 48999.0));
        assertEquals("SOON in 1000 km", service(dates, SERVICE, 49000.0));
        assertEquals("SOON due now", service(dates, SERVICE, 50000.0));
        assertEquals("OVERDUE overdue by 300 km", service(dates, SERVICE, 50300.0));
        //without an odometer there is no warning
        assertEquals("NORMAL at 50000 km", service(dates, SERVICE, Double.NaN));
        assertEquals("SOON in 500 mi", text(dates.service(SERVICE, 50000 - 500 * KangooValues.KM_PER_MILE, true)));
    }

    @Test
    public void theMoreUrgentOneOfDateAndDistanceCounts() {
        ServiceDates dates = dates(SERVICE, 50000, null);
        LocalDate early = SERVICE.minusDays(100);
        assertEquals("NORMAL 15 Mar 2027", service(dates, early, 45000.0));
        assertEquals("SOON in 800 km", service(dates, early, 49200.0));
        assertEquals("OVERDUE overdue since 15 Mar", service(dates, SERVICE.plusDays(1), 49200.0));
        assertEquals("OVERDUE overdue by 1 km", service(dates, SERVICE, 50001.0));
    }

    @Test
    public void inspectionIsDueDuringItsMonth() {
        ServiceDates dates = dates(null, 0, YearMonth.of(2027, 6));
        assertEquals("NORMAL Jun 2027", text(dates.inspection(LocalDate.of(2027, 5, 3))));
        assertEquals("SOON in 4 weeks", text(dates.inspection(LocalDate.of(2027, 5, 4))));
        assertEquals("SOON tomorrow", text(dates.inspection(LocalDate.of(2027, 5, 31))));
        assertEquals("SOON due this month", text(dates.inspection(LocalDate.of(2027, 6, 1))));
        assertEquals("SOON due this month", text(dates.inspection(LocalDate.of(2027, 6, 30))));
        assertEquals("OVERDUE overdue since Jun", text(dates.inspection(LocalDate.of(2027, 7, 1))));
        assertEquals("OVERDUE overdue since Jun 2027", text(dates.inspection(LocalDate.of(2028, 1, 1))));
    }

    @Test
    public void neverRemindsButShowsWhatIsOverdue() {
        ServiceDates dates = dates(SERVICE, 50000, YearMonth.of(2027, 2));
        dates.lead = ServiceDates.NEVER;
        assertEquals("NORMAL 15 Mar 2027", service(dates, SERVICE, 49999.0));
        assertEquals("OVERDUE overdue since Feb", text(dates.inspection(SERVICE)));
        assertTrue(dates.reminders(SERVICE, 49999.0, false).isEmpty());
        assertNull(dates.nextChange(SERVICE.minusYears(1)));
    }

    @Test
    public void remindersNameTheTarget() {
        ServiceDates dates = dates(null, 50000, YearMonth.of(2027, 4));
        List<String> texts = new ArrayList<String>();
        for (ServiceDates.Due due : dates.reminders(SERVICE, 49500.0, false)) texts.add(due.title() + ", " + due.when());
        assertEquals(Arrays.asList("Service in 500 km, at 50000 km", "Inspection in 2 weeks, in Apr 2027"), texts);
        assertEquals("on 15 Mar 2027", dates(SERVICE, 0, null).service(SERVICE, Double.NaN, false).when());
    }

    @Test
    public void notifiesOnceBeforeAndOnceOnTheDay() {
        ServiceDates dates = dates(SERVICE, 0, null);
        ServiceDates.Due soon = dates.service(SERVICE.minusDays(20), Double.NaN, false);
        ServiceDates.Due today = dates.service(SERVICE, Double.NaN, false);
        ServiceDates.Due overdue = dates.service(SERVICE.plusDays(9), Double.NaN, false);

        assertFalse(dates.isNotified(soon, null));
        String key = dates.notificationKey(soon);
        assertTrue(dates.isNotified(dates.service(SERVICE.minusDays(1), Double.NaN, false), key));
        assertFalse(dates.isNotified(today, key));
        key = dates.notificationKey(today);
        assertTrue(dates.isNotified(overdue, key));
        assertTrue(dates.isNotified(soon, key));

        //another date starts again
        dates.service = SERVICE.plusDays(1);
        assertFalse(dates.isNotified(dates.service(SERVICE, Double.NaN, false), key));
    }

    @Test
    public void nextChangeIsTheNextStartOrDay() {
        ServiceDates dates = dates(SERVICE, 0, YearMonth.of(2027, 4));
        assertEquals(SERVICE.minusWeeks(4), dates.nextChange(LocalDate.of(2026, 12, 28)));
        assertEquals(LocalDate.of(2027, 3, 4), dates.nextChange(SERVICE.minusWeeks(4)));
        assertEquals(SERVICE, dates.nextChange(LocalDate.of(2027, 3, 4)));
        assertEquals(LocalDate.of(2027, 4, 1), dates.nextChange(SERVICE));
        assertNull(dates.nextChange(LocalDate.of(2027, 4, 1)));
    }

    @Test
    public void readsWhatItHasStored() {
        assertEquals(SERVICE, ServiceDates.parseDate(ServiceDates.store(SERVICE)));
        assertEquals(YearMonth.of(2027, 6), ServiceDates.parseMonth(ServiceDates.store(YearMonth.of(2027, 6))));
        assertNull(ServiceDates.parseDate(ServiceDates.store(null)));
        assertNull(ServiceDates.parseDate("2027-02-30"));
        assertNull(ServiceDates.parseMonth("x"));
    }

    @Test
    public void readsTheOdometerInBothUnits() {
        assertEquals(121800, ServiceDates.parseOdometer(" 121800 ", false));
        assertEquals(0, ServiceDates.parseOdometer("", false));
        assertEquals(0, ServiceDates.parseOdometer("0", false));
        assertEquals(0, ServiceDates.parseOdometer("999999", true));
        for (int miles : new int[]{1, 7, 75683}) {
            assertEquals(miles + " mi", ServiceDates.distance(ServiceDates.parseOdometer("" + miles, true), true));
        }
    }

    private static String car(int km, int months, boolean miles) {
        int[] raw = new int[200];
        raw[KangooSignals.Index.SERVICE_DISTANCE] = km;
        raw[KangooSignals.Index.SERVICE_MONTHS] = months;
        return new KangooValues(raw).service(miles);
    }

    @Test
    public void showsWhatTheCarReports() {
        assertEquals("12000 km / 7 months", car(12000, 7, false));
        assertEquals("7456 mi / 1 month", car(12000, 1, true));
        assertEquals("0 km / 0 months", car(0, 0, false));
        assertEquals("- / 7 months", car(0xFFFF, 7, false));
        assertEquals("-", car(KangooValues.UNKNOWN, 0xFF, false));
    }
}
