package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Asks GitHub for the releases of this app, at most once a day after the start or with a button in the settings.
 * It only reads the public list: nothing about the user, the device or the car is sent, and nothing is downloaded
 * or installed. The user opens the download page in the browser.
 *
 * All methods except for read() must be called on the main thread.
 */
final class UpdateCheck {

    enum Result {NONE, DONE, NO_INTERNET, NO_ANSWER}

    static final String SETTING = "updatecheckon";
    static final String SETTING_PRE_RELEASES = "updateprereleases";
    //ms since 1970, the last answer of GitHub
    private static final String LAST_CHECK = "updatelastcheck";
    //both are stored, so that the choice of the versions needs no new request
    private static final String NEWEST_RELEASE = "updatenewestrelease";
    private static final String NEWEST_VERSION = "updatenewestversion";

    private static final String TAG = "UpdateCheck";
    private static final String RELEASES =
            "https://api.github.com/repos/TheSmartGerman/KangooZESpy/releases?per_page=100";
    private static final long INTERVAL = 24L * 60L * 60L * 1000L;
    //after a failure
    private static final long RETRY_INTERVAL = 60L * 60L * 1000L;
    private static final int TIMEOUT = 10000;
    private static final int MAX_LENGTH = 4 * 1024 * 1024;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static boolean running = false;
    private static long lastAttempt = 0L;
    //of this process
    private static Result lastResult = Result.NONE;
    private static Runnable listener = null;

    private UpdateCheck() {
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
    }

    static boolean isEnabled(Context context) {
        return settings(context).getBoolean(SETTING, true);
    }

    //who uses an alpha or beta version wants to know about the next one
    static boolean isWithPreReleases(Context context) {
        AppVersion own = ownVersion();
        return settings(context).getBoolean(SETTING_PRE_RELEASES, own != null && own.isPreRelease());
    }

    static AppVersion ownVersion() {
        return AppVersion.parse(BuildConfig.VERSION_NAME);
    }

    static boolean isRunning() {
        return running;
    }

    //the result of the last check, also of an earlier start
    static Result result(Context context) {
        if (lastResult != Result.NONE) return lastResult;
        return settings(context).getLong(LAST_CHECK, 0L) > 0L ? Result.DONE : Result.NONE;
    }

    //the newer version that was found, or null
    static AppVersion available(Context context, boolean withPreReleases) {
        AppVersion own = ownVersion();
        AppVersion newest = AppVersion.parse(
                settings(context).getString(withPreReleases ? NEWEST_VERSION : NEWEST_RELEASE, null));
        return own != null && newest != null && newest.compareTo(own) > 0 ? newest : null;
    }

    //for the mark on the icon of the settings
    static boolean isToBeShown(Context context) {
        return isEnabled(context) && available(context, isWithPreReleases(context)) != null;
    }

    //called when a check has ended, until removeListener()
    static void setListener(Runnable newListener) {
        listener = newListener;
    }

    static void removeListener(Runnable oldListener) {
        if (listener == oldListener) listener = null;
    }

    static void checkAtStart(Context context) {
        if (!isEnabled(context)) return;
        long age = System.currentTimeMillis() - settings(context).getLong(LAST_CHECK, 0L);
        //negative if the clock was changed
        if (age >= 0L && age < INTERVAL) return;
        if (lastAttempt != 0L && SystemClock.elapsedRealtime() - lastAttempt < RETRY_INTERVAL) return;
        check(context);
    }

    static void check(Context context) {
        if (running) return;
        running = true;
        lastAttempt = SystemClock.elapsedRealtime();
        final Context application = context.getApplicationContext();
        Thread thread = new Thread("Update check") {
            @Override
            public void run() {
                String releases = null;
                Result result = Result.NO_ANSWER;
                try {
                    Network network = findInternet(application);
                    if (network == null) result = Result.NO_INTERNET;
                    else {
                        releases = read((HttpURLConnection) network.openConnection(new URL(RELEASES)));
                        result = Result.DONE;
                    }
                }
                //a SecurityException is possible if the network has just gone
                catch (IOException | RuntimeException e) {
                    Log.w(TAG, "No answer", e);
                }
                final String answer = releases;
                final Result ended = result;
                HANDLER.post(() -> finish(application, ended, answer));
            }
        };
        thread.setDaemon(true);
        thread.start();
    }

    private static void finish(Context context, Result result, String releases) {
        running = false;
        lastResult = result;
        if (releases != null) {
            settings(context).edit()
                    .putLong(LAST_CHECK, System.currentTimeMillis())
                    .putString(NEWEST_RELEASE, name(AppVersion.newest(releases, false)))
                    .putString(NEWEST_VERSION, name(AppVersion.newest(releases, true)))
                    .apply();
        }
        if (listener != null) listener.run();
    }

    private static String name(AppVersion version) {
        return version == null ? null : version.name;
    }

    //the WLAN of an adapter has no internet access, but the mobile network may have it at the same time
    @SuppressWarnings("deprecation")
    private static Network findInternet(Context context) {
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network active = manager.getActiveNetwork();
        if (hasInternet(manager, active)) return active;
        for (Network network : manager.getAllNetworks()) {
            if (hasInternet(manager, network)) return network;
        }
        return null;
    }

    private static boolean hasInternet(ConnectivityManager manager, Network network) {
        NetworkCapabilities capabilities = network == null ? null : manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    //the answer as text
    static String read(HttpURLConnection connection) throws IOException {
        try {
            connection.setConnectTimeout(TIMEOUT);
            connection.setReadTimeout(TIMEOUT);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            //otherwise Android sends the model of the device and its own version
            connection.setRequestProperty("User-Agent", "KangooZESpy");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + code);

            ByteArrayOutputStream text = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            try (InputStream in = connection.getInputStream()) {
                int count;
                while ((count = in.read(buffer)) >= 0) {
                    text.write(buffer, 0, count);
                    if (text.size() > MAX_LENGTH) throw new IOException("Too long");
                }
            }
            return text.toString("UTF-8");
        }
        finally {
            connection.disconnect();
        }
    }
}
