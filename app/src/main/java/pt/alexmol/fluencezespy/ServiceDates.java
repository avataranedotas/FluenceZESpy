package pt.alexmol.fluencezespy;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The dates for the service and the inspection that the user has entered, and when they are due. They are only
 * stored on the device and do not come from the car.
 *
 * Uses no Android classes, so that it can be tested on the JVM.
 */
final class ServiceDates {

    enum Level { NORMAL, SOON, OVERDUE }

    //positions in R.array.service_lead_array
    static final int DEFAULT_LEAD = 1;
    static final int NEVER = 3;
    private static final int[] LEAD_WEEKS = {2, 4, 8};
    private static final int[] LEAD_KM = {500, 1000, 2000};

    private static final int MAX_ODOMETER = 999999;     //km

    //what a reminder is about, also a part of the name of its setting
    static final String SERVICE = "Service";
    static final String INSPECTION = "Inspection";

    /** One line on the page "General" */
    static final class Due {
        final String name;
        final Level level;
        //for the page, like "15 Mar 2027", "in 3 weeks" or "overdue since 15 Mar"
        final String text;
        //what was entered and has caused the level, like "15 Mar 2027"
        final String target;
        //the day or the distance has come: the second and last notification
        final boolean reached;

        private Due(String name, Level level, String text, String target, boolean reached) {
            this.name = name;
            this.level = level;
            this.text = text;
            this.target = target;
            this.reached = reached;
        }

        //like "Inspection in 3 weeks"
        String title() {
            return name + " " + text;
        }

        //like "in Jun 2027"
        String when() {
            if (target.startsWith("at ")) return target;
            return (name.equals(INSPECTION) ? "in " : "on ") + target;
        }
    }

    //null = not set
    LocalDate service;
    //km as on the dashboard, 0 = not set
    int serviceOdometer;
    YearMonth inspection;
    int lead = DEFAULT_LEAD;


    //****************************************************************************************
    // Texts of the settings
    //****************************************************************************************

    static LocalDate parseDate(String text) {
        try {
            return text == null ? null : LocalDate.parse(text);
        }
        catch (DateTimeException e) {
            return null;
        }
    }

    static YearMonth parseMonth(String text) {
        try {
            return text == null ? null : YearMonth.parse(text);
        }
        catch (DateTimeException e) {
            return null;
        }
    }

    static String store(Object date) {
        return date == null ? null : date.toString();
    }

    //the odometer in km, or 0 if the text is not one
    static int parseOdometer(String text, boolean miles) {
        try {
            double value = Integer.parseInt(text.trim());
            long km = Math.round(miles ? value * KangooValues.KM_PER_MILE : value);
            return km > 0 && km <= MAX_ODOMETER ? (int) km : 0;
        }
        catch (NumberFormatException e) {
            return 0;
        }
    }

    static String text(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US));
    }

    static String text(YearMonth month) {
        return month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US));
    }

    static String distance(double km, boolean miles) {
        return KangooValues.text(miles ? km / KangooValues.KM_PER_MILE : km, 0, miles ? " mi" : " km");
    }


    //****************************************************************************************
    // What is due
    //****************************************************************************************

    //null if nothing is set. The odometer is NaN if it is not known
    Due service(LocalDate today, double odometer, boolean miles) {
        Due byDate = service == null ? null
                : due(SERVICE, today, service, service, text(service), shortText(service, today));
        Due byDistance = serviceOdometer == 0 ? null : serviceByDistance(odometer, miles);
        if (byDate == null) return byDistance;
        return byDistance != null && byDistance.level.compareTo(byDate.level) > 0 ? byDistance : byDate;
    }

    private Due serviceByDistance(double odometer, boolean miles) {
        String target = "at " + distance(serviceOdometer, miles);
        double left = serviceOdometer - odometer;
        if (left < 0.0) {
            return new Due(SERVICE, Level.OVERDUE, "overdue by " + distance(-left, miles), target, true);
        }
        //also if the odometer is not known
        if (lead == NEVER || !(left <= LEAD_KM[lead])) return new Due(SERVICE, Level.NORMAL, target, target, false);
        return new Due(SERVICE, Level.SOON, left < 1.0 ? "due now" : "in " + distance(left, miles), target, left < 1.0);
    }

    //Due during the whole month: it starts with the first day and is over after the last one. Null if it is not set
    Due inspection(LocalDate today) {
        if (inspection == null) return null;
        String since = inspection.format(DateTimeFormatter.ofPattern(
                inspection.getYear() == today.getYear() ? "MMM" : "MMM yyyy", Locale.US));
        return due(INSPECTION, today, inspection.atDay(1), inspection.atEndOfMonth(), text(inspection), since);
    }

    private Due due(String name, LocalDate today, LocalDate first, LocalDate last, String target, String since) {
        long days = ChronoUnit.DAYS.between(today, first);
        if (today.isAfter(last)) return new Due(name, Level.OVERDUE, "overdue since " + since, target, true);
        if (lead == NEVER || days > LEAD_WEEKS[lead] * 7L) return new Due(name, Level.NORMAL, target, target, false);
        String text;
        if (days >= 14) text = "in " + days / 7 + " weeks";
        else if (days > 1) text = "in " + days + " days";
        else if (days == 1) text = "tomorrow";
        else text = first.equals(last) ? "today" : "due this month";
        return new Due(name, Level.SOON, text, target, days <= 0);
    }

    private static String shortText(LocalDate date, LocalDate today) {
        return date.format(DateTimeFormatter.ofPattern(
                date.getYear() == today.getYear() ? "d MMM" : "d MMM yyyy", Locale.US));
    }


    //****************************************************************************************
    // Reminders
    //****************************************************************************************

    //what the user wants to be reminded of today, may be empty
    List<Due> reminders(LocalDate today, double odometer, boolean miles) {
        List<Due> reminders = new ArrayList<Due>();
        if (lead == NEVER) return reminders;
        for (Due due : new Due[]{service(today, odometer, miles), inspection(today)}) {
            if (due != null && due.level != Level.NORMAL) reminders.add(due);
        }
        return reminders;
    }

    //One notification when the lead time starts and one on the day itself. A changed date starts again.
    String notificationKey(Due due) {
        String entered = due.name.equals(SERVICE) ? service + "/" + serviceOdometer : String.valueOf(inspection);
        return entered + (due.reached ? "/reached" : "/soon");
    }

    //whether the last notification, with the key that was stored for it, covers this one
    boolean isNotified(Due due, String lastKey) {
        String key = notificationKey(due);
        return key.equals(lastKey) || !due.reached && key.replace("/soon", "/reached").equals(lastKey);
    }

    //the next day after this one on which a date can become a new reminder, or null
    LocalDate nextChange(LocalDate today) {
        if (lead == NEVER) return null;
        LocalDate next = null;
        for (LocalDate due : new LocalDate[]{service, inspection == null ? null : inspection.atDay(1)}) {
            if (due == null) continue;
            for (LocalDate day : new LocalDate[]{due.minusWeeks(LEAD_WEEKS[lead]), due}) {
                if (day.isAfter(today) && (next == null || day.isBefore(next))) next = day;
            }
        }
        return next;
    }
}
