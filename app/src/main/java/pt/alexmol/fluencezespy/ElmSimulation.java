package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The switch for the simulated ELM327, with synthetic data (SimulatedElmTransport) or with a recorded
 * drive (ReplayElmTransport). It only exists in debug builds, in all other builds the stored settings
 * are ignored.
 */
class ElmSimulation {

    static final boolean AVAILABLE = BuildConfig.DEBUG;

    static final String SETTING = "simulationon";
    //path of the recorded drive, missing for synthetic data
    static final String SETTING_FILE = "replayfile";

    private static final String SYNTHETIC = "synthetic";

    //the drive that was loaded last. It keeps its position between two connections.
    private static File driveFile = null;
    private static RecordedDrive drive = null;
    private static long driveStart = 0;

    static boolean isEnabled(Context context) {
        return AVAILABLE && settings(context).getBoolean(SETTING, false);
    }

    //null if there is no replay
    static File replayFile(Context context) {
        String path = isEnabled(context) ? settings(context).getString(SETTING_FILE, null) : null;
        return path == null ? null : new File(path);
    }

    //Where the values come from. Null for the car.
    static String source(Context context) {
        if (!isEnabled(context)) return null;
        File file = replayFile(context);
        return file == null ? SYNTHETIC : file.getPath();
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
    }

    //reads the file, not on the main thread
    static RecordedDrive read(File file) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            return new RecordedDrive(reader);
        }
    }

    //reads the file unless this was already done, not on the main thread
    static RecordedDrive load(File file) throws IOException {
        synchronized (ElmSimulation.class) {
            if (drive != null && file.equals(driveFile)) return drive;
        }
        RecordedDrive loaded = read(file);
        synchronized (ElmSimulation.class) {
            driveFile = file;
            drive = loaded;
            driveStart = DiagnosticFiles.startMillis(file);
            return drive;
        }
    }

    //null if there is no replay or if its file is not loaded yet
    static synchronized RecordedDrive drive(Context context) {
        return drive != null && driveFile.equals(replayFile(context)) ? drive : null;
    }

    //begins at the start and with the normal speed again
    static synchronized void unload() {
        drive = null;
    }

    //during a replay the time of the recording, so that speeds and durations are right in fast forward
    static synchronized long timeMillis(Context context) {
        RecordedDrive current = drive(context);
        return current == null ? System.currentTimeMillis() : driveStart + current.positionMillis();
    }

    //marks the screen, so that nobody takes the values for those of the car
    static void showLabel(AppCompatActivity activity) {
        if (!AVAILABLE) return;
        File file = replayFile(activity);
        activity.getSupportActionBar().setSubtitle(!isEnabled(activity) ? null
                : file == null ? activity.getString(R.string.simulation_label)
                : activity.getString(R.string.replay_label, DiagnosticFiles.name(file)));
    }
}
