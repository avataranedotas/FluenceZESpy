package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.util.Locale;

/**
 * Watches the cells while the connection runs, also in the background, and speaks the warnings. See CellWarning.
 * Everything here runs on the main thread, except isWanted().
 */
final class CellAlarm implements MyBus.Listener {

    static final String SETTING_LOW_ON = "cellwarninglow";
    static final String SETTING_LOW_LIMIT = "cellwarninglowlimit";                  //mV
    static final String SETTING_DIFFERENCE_ON = "cellwarningdifference";
    static final String SETTING_DIFFERENCE_LIMIT = "cellwarningdifferencelimit";    //mV
    static final String SETTING_VOICE = "cellwarningvoice";
    static final String SETTING_GERMAN = "cellwarninggerman";

    //the only one, it belongs to the connection
    private static CellAlarm current = null;
    private static volatile boolean on = false;
    private static volatile boolean urgent = false;

    private final Context context;
    private final CellWarning warning = new CellWarning();
    private final CellVoice voice;
    private int highest = KangooValues.UNKNOWN;
    private boolean moving = false;
    private boolean charging = false;

    private CellAlarm(Context context) {
        this.context = context;
        voice = new CellVoice(context);
        readLimits();
    }

    static void start(Context applicationContext) {
        stop();
        current = new CellAlarm(applicationContext);
        MyBus.getInstance().register(current);
    }

    static void stop() {
        if (current == null) return;
        MyBus.getInstance().unregister(current);
        current.voice.release();
        current = null;
        setWatching(false, false);
    }

    static void setWatching(boolean isOn, boolean isUrgent) {
        on = isOn;
        urgent = isUrgent;
    }

    //The high speed mode leaves the cells out, unless they are watched. Then every five seconds is enough until a
    //limit is passed.
    static boolean isWanted(boolean second, boolean fiveSeconds) {
        return on && (fiveSeconds || second && urgent);
    }

    //null without a connection
    static CellWarning warning() {
        return current == null ? null : current.warning;
    }

    static boolean isActive(CellWarning.Kind kind) {
        return current != null && current.warning.isActive(kind);
    }

    static boolean isGerman(SharedPreferences settings) {
        return settings.getBoolean(SETTING_GERMAN, Locale.getDefault().getLanguage().equals("de"));
    }

    private SharedPreferences settings() {
        return context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
    }

    private void readLimits() {
        SharedPreferences settings = settings();
        warning.setLimits(
                settings.getBoolean(SETTING_LOW_ON, false)
                        ? settings.getInt(SETTING_LOW_LIMIT, CellWarning.DEFAULT_VOLTAGE) : CellWarning.OFF,
                settings.getBoolean(SETTING_DIFFERENCE_ON, false)
                        ? settings.getInt(SETTING_DIFFERENCE_LIMIT, CellWarning.DEFAULT_DIFFERENCE) : CellWarning.OFF);
        on = warning.isOn();
    }

    @Override
    public void onBusEvent(Object event) {
        if (!(event instanceof BTELMTaskResultEvent)) return;
        int number = ((BTELMTaskResultEvent) event).getResult()[0];
        int value = ((BTELMTaskResultEvent) event).getResult()[1];

        //no car or no adapter
        if (number == 1 && value != 2) endDrive();

        switch (number - KangooSignals.EVENT_OFFSET) {
            case KangooSignals.Index.VEHICLE_SPEED:
                moving = KangooValues.isMoving(value);
                //the high speed mode does not read whether the car is charging
                if (moving) charging = false;
                break;
            case KangooSignals.Index.KEY_STATE:
                if (value == 0) endDrive();
                break;
            case KangooSignals.Index.TIME_TO_FULL_CHARGE:
                charging = KangooSignals.isCharging(value);
                if (charging) endDrive();
                break;
            case KangooSignals.Index.MAX_CELL_VOLTAGE:
                highest = value;
                break;
            case KangooSignals.Index.MIN_CELL_VOLTAGE:
                //the same answer has brought the highest one just before
                onCells(value);
                highest = KangooValues.UNKNOWN;
                break;
            default:
        }
    }

    private void endDrive() {
        moving = false;
        warning.reset();
        urgent = false;
    }

    private void onCells(int lowest) {
        readLimits();
        StringBuilder text = new StringBuilder();
        SharedPreferences settings = settings();
        boolean german = isGerman(settings);
        for (CellWarning.Kind kind : warning.update(highest, lowest, moving && !charging,
                SystemClock.elapsedRealtime())) {
            if (text.length() > 0) text.append(' ');
            text.append(CellWarning.speech(kind, warning.worst(kind), german, ElmSimulation.source(context) != null));
        }
        urgent = warning.isUrgent();
        if (text.length() > 0 && settings.getBoolean(SETTING_VOICE, false)) voice.speak(text.toString(), german);
    }
}
