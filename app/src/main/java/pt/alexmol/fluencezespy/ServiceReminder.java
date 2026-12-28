package pt.alexmol.fluencezespy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PersistableBundle;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

import pt.alexmol.fluencezespy.KangooSignals.Index;

/**
 * Stores the ServiceDates and shows a notification for them while the app is closed, if the user wants that. The
 * system may run the job some hours later than planned.
 */
public class ServiceReminder extends JobService {

    static final String SETTING_NOTIFY = "serviceNotify";
    private static final String SETTING_SERVICE = "serviceDate";
    private static final String SETTING_ODOMETER = "serviceOdometer";
    private static final String SETTING_INSPECTION = "inspectionMonth";
    private static final String SETTING_LEAD = "serviceLead";
    //with the name of the reminder, the last one that was shown, see ServiceDates.notificationKey()
    private static final String NOTIFIED = "serviceNotified";

    private static final String TAG = "ServiceReminder";
    private static final String CHANNEL = "service";
    private static final int JOB_ID = 1;
    private static final String JOB_DAY = "day";
    private static final int HOUR = 9;
    //ElmService has the 1
    private static final int NOTIFICATION_SERVICE_DATE = 2;
    private static final int NOTIFICATION_INSPECTION = 3;

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
    }

    static ServiceDates load(Context context) {
        SharedPreferences settings = settings(context);
        ServiceDates dates = new ServiceDates();
        dates.service = ServiceDates.parseDate(settings.getString(SETTING_SERVICE, null));
        dates.serviceOdometer = settings.getInt(SETTING_ODOMETER, 0);
        dates.inspection = ServiceDates.parseMonth(settings.getString(SETTING_INSPECTION, null));
        dates.lead = Math.max(0, Math.min(ServiceDates.NEVER, settings.getInt(SETTING_LEAD, ServiceDates.DEFAULT_LEAD)));
        return dates;
    }

    static void save(SharedPreferences.Editor editor, ServiceDates dates) {
        editor.putString(SETTING_SERVICE, ServiceDates.store(dates.service));
        editor.putInt(SETTING_ODOMETER, dates.serviceOdometer);
        editor.putString(SETTING_INSPECTION, ServiceDates.store(dates.inspection));
        editor.putInt(SETTING_LEAD, dates.lead);
    }

    static boolean isNotifying(Context context) {
        return settings(context).getBoolean(SETTING_NOTIFY, false);
    }

    //with the last odometer of the car, also during a simulation
    private static List<ServiceDates.Due> reminders(Context context, ServiceDates dates) {
        SharedPreferences settings = settings(context);
        int[] values = new int[200];
        Arrays.fill(values, KangooValues.UNKNOWN);
        for (int index : new int[]{Index.ODOMETER, Index.ODOMETER_TIME}) {
            values[index] = settings.getInt("valoresmemorizados" + index, KangooValues.UNKNOWN);
        }
        DriveStatistics.removeOldOdometer(values);
        return dates.reminders(LocalDate.now(), new KangooValues(values).odometer(),
                settings.getBoolean("milesmodeon", false));
    }

    private static boolean isNew(Context context, ServiceDates dates, ServiceDates.Due due) {
        return !dates.isNotified(due, settings(context).getString(NOTIFIED + due.name, null));
    }

    /** Plans the next notification. Call after each change of the dates or the odometer. */
    static void schedule(Context context) {
        schedule(context, false);
    }

    private static void schedule(Context context, boolean again) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        ServiceDates dates = load(context);
        LocalDate day = null;
        if (isNotifying(context)) {
            LocalDate today = LocalDate.now();
            day = dates.nextChange(today);
            for (ServiceDates.Due due : reminders(context, dates)) {
                if (isNew(context, dates, due)) day = LocalDateTime.now().getHour() < HOUR ? today : today.plusDays(1);
            }
        }
        if (day == null) {
            scheduler.cancel(JOB_ID);
            return;
        }

        //An earlier one checks the dates again. It must not be moved each time the app is closed.
        JobInfo planned = scheduler.getPendingJob(JOB_ID);
        if (!again && planned != null && planned.getExtras().getLong(JOB_DAY) <= day.toEpochDay()) return;

        ZonedDateTime time = day.atTime(HOUR, 0).atZone(ZoneId.systemDefault());
        PersistableBundle extras = new PersistableBundle();
        extras.putLong(JOB_DAY, day.toEpochDay());
        scheduler.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(context, ServiceReminder.class))
                .setMinimumLatency(Math.max(0L, Duration.between(ZonedDateTime.now(), time).toMillis()))
                .setPersisted(true)
                .setExtras(extras)
                .build());
    }

    @Override
    public boolean onStartJob(JobParameters parameters) {
        if (isNotifying(this)) {
            ServiceDates dates = load(this);
            for (ServiceDates.Due due : reminders(this, dates)) {
                if (isNew(this, dates, due) && show(due)) {
                    settings(this).edit().putString(NOTIFIED + due.name, dates.notificationKey(due)).apply();
                }
            }
        }
        schedule(this, true);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        return false;
    }

    //returns false if the user does not allow it
    private boolean show(ServiceDates.Due due) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.service_channel_name), NotificationManager.IMPORTANCE_DEFAULT));
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "Notifications are not allowed");
            return false;
        }

        PendingIntent openApp = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.mipmap.ic_notification_2_launcher)
                .setContentTitle(due.title())
                .setContentText(getString(R.string.reminder_due, due.when()))
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build();
        manager.notify(due.name.equals(ServiceDates.SERVICE) ? NOTIFICATION_SERVICE_DATE : NOTIFICATION_INSPECTION,
                notification);
        return true;
    }
}
