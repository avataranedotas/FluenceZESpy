package pt.alexmol.fluencezespy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.app.TaskStackBuilder;

/**
 * Owns the connection to the ELM327 (BTELMAsyncTask), so that it does not depend on an activity.
 *
 * With the setting "Run in background" it is a foreground service with a notification. Without the
 * setting it is a plain started service without notification: the task ends by itself soon after
 * the app has left the foreground, and the system does not keep such a service for long either.
 *
 * The service runs as long as the task. Everything here runs on the main thread.
 */
public class ElmService extends Service {

    private static final String TAG = "ElmService";
    private static final String CHANNEL_BACKGROUND = "background";
    private static final int NOTIFICATION_ID = 1;

    //Static, because the thread of a canceled task may still be ending when the service is already
    //destroyed. There must never be a second connection at the same time.
    private static BTELMAsyncTask tarefa = null;
    private static ElmService instance = null;
    //a new task is wanted, but onStartCommand() did not run yet or the canceled task is still ending
    private static boolean startWanted = false;


    //Starts the connection unless it is already running. If a canceled one is still ending, the new
    //one follows after it. Only call from an activity in the foreground: from the background the
    //system throws an IllegalStateException.
    static void start(Context context) {

        if (tarefa != null && !tarefa.isCancelled()) return;

        //startService() instead of startForegroundService(), which is not needed from the foreground
        //and would crash the app if startForeground() did not follow in every case
        startWanted = true;
        try {
            context.startService(new Intent(context, ElmService.class));
        }
        catch (IllegalStateException e) {
            startWanted = false;
            throw e;
        }
    }

    //Returns true if a task was running or ending. Its end is reported by the event 2,4 or 2,5.
    static boolean cancel() {
        startWanted = false;
        if (tarefa == null) return false;
        tarefa.cancel();
        return true;
    }

    static boolean isRunning() {
        return tarefa != null || startWanted;
    }

    //shows the notification again after the user has allowed notifications
    static void refreshNotification() {
        if (instance != null && tarefa != null) instance.updateForeground();
    }


    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.createNotificationChannel(new NotificationChannel(CHANNEL_BACKGROUND,
                getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (startWanted) {
            //also while an old task is still ending, as the app is surely in the foreground only now
            updateForeground();
            if (tarefa == null) startTask();
        }
        //canceled before it was started
        else if (tarefa == null) stopSelf();

        //after the process was killed the user has to open the app again
        return START_NOT_STICKY;
    }

    private void startTask() {
        startWanted = false;
        tarefa = new BTELMAsyncTask(getApplicationContext(), new Runnable() {
            @Override
            public void run() {
                taskFinished();
            }
        });
        CellAlarm.start(getApplicationContext());
        tarefa.start();
    }

    //the thread has ended, socket, receivers and wake lock are released
    private static void taskFinished() {
        tarefa = null;
        CellAlarm.stop();

        //without instance the service was destroyed, a wanted start then follows in onStartCommand()
        if (instance == null) return;

        if (startWanted) instance.startTask();
        else instance.stopSelf();
    }

    //the user has removed the app from the recent apps
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (!cancel()) stopSelf();
    }

    //called after stopSelf(), or by the system some time after the app has left the foreground
    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        //startWanted stays as it is, a start() after stopSelf() creates a new service
        if (tarefa != null) tarefa.cancel();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }


    private void updateForeground() {

        boolean background = getSharedPreferences("pt.alexmol.fluencezespy.settings", 0)
                .getBoolean("backgroundmodeon", false);

        //Without the Bluetooth permission the task ends at once, only the simulation goes on, as a plain
        //service. Android 14+ also allows the type connectedDevice with CHANGE_NETWORK_STATE, for WLAN.
        if (background && (PermissionHelper.hasBluetoothConnect(this) || ElmConnection.isWlan(this))) {
            try {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            }
            //Android 12+ restrictions: go on as a plain service, which works while the app is open
            catch (IllegalStateException | SecurityException e) {
                Log.w(TAG, "startForeground refused", e);
            }
        }
        else ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
    }

    private Notification buildNotification() {

        // The stack builder object will contain an artificial back stack for the
        // started Activity.
        // This ensures that navigating backward from the Activity leads out of
        // your application to the Home screen.
        TaskStackBuilder stackBuilder = TaskStackBuilder.create(this);
        stackBuilder.addNextIntent(new Intent(this, MainActivity.class));

        PendingIntent resultPendingIntent = stackBuilder.getPendingIntent(0,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_BACKGROUND)
                .setSmallIcon(R.mipmap.ic_notification_2_launcher)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notification_channel_name))
                .setAutoCancel(false)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                //without this Android 12+ may delay the notification by 10 seconds
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(resultPendingIntent)
                .build();
    }
}
