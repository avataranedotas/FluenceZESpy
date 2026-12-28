package pt.alexmol.fluencezespy;

import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;

import java.util.Locale;

/**
 * The display of the device as one line of text for "Diagnostic data", to understand how the app looks there.
 * The zoom and the size of the fonts are only named if the user changed them.
 */
final class DisplayInfo {

    private DisplayInfo() {
    }

    //context must be the application context, it follows the changes of the configuration
    static String describe(Context context) {
        Configuration configuration = context.getResources().getConfiguration();
        DisplayMetrics metrics = new DisplayMetrics();
        DisplayManager manager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        Display display = manager == null ? null : manager.getDisplay(Display.DEFAULT_DISPLAY);
        //the whole display, with the bars of the system
        if (display != null) display.getRealMetrics(metrics);
        return text(metrics.widthPixels, metrics.heightPixels, configuration.densityDpi,
                DisplayMetrics.DENSITY_DEVICE_STABLE, configuration.screenWidthDp, configuration.screenHeightDp,
                configuration.fontScale, PageFragment.isTabletMode());
    }

    /**
     * @param dpi        with the zoom of the user
     * @param defaultDpi as the device was delivered. A lower resolution selected in the settings of the
     *                   device also changes dpi, therefore the text names both.
     * @param widthDp    the space for the app
     */
    static String text(int widthPixels, int heightPixels, int dpi, int defaultDpi, int widthDp, int heightDp,
                       float fontScale, boolean tabletView) {
        StringBuilder text = new StringBuilder("Display ");
        if (widthPixels > 0 && heightPixels > 0) text.append(widthPixels).append(" x ").append(heightPixels).append(" px, ");
        text.append(dpi).append(" dpi, ").append(widthDp).append(" x ").append(heightDp).append(" dp, ");
        text.append(widthDp > heightDp ? "landscape" : "portrait").append(tabletView ? ", tablet view" : ", phone view");
        if (defaultDpi > 0 && dpi != defaultDpi) {
            text.append(", display size ").append(percent((float) dpi / defaultDpi)).append(" of ").append(defaultDpi).append(" dpi");
        }
        if (!percent(fontScale).equals("100 %")) text.append(", font size ").append(percent(fontScale));
        return text.toString();
    }

    private static String percent(float factor) {
        return String.format(Locale.US, "%d %%", Math.round(factor * 100));
    }

    //Writes a line now and after each change, for example if the device is turned, until the log is closed
    static void logTo(ElmTrafficLog log, final Context context) {
        final String[] last = {describe(context)};
        log.note(last[0]);
        final ComponentCallbacks callbacks = new ComponentCallbacks() {
            @Override
            public void onConfigurationChanged(Configuration configuration) {
                String now = describe(context);
                if (now.equals(last[0])) return;
                last[0] = now;
                log.note(now);
            }

            @Override
            public void onLowMemory() {
            }
        };
        context.registerComponentCallbacks(callbacks);
        log.onClose(() -> context.unregisterComponentCallbacks(callbacks));
    }
}
