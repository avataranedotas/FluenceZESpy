package pt.alexmol.fluencezespy;

import android.graphics.Color;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

/**
 * What the pages have in common. Each page but the journal has four layouts with the same ids: portrait and
 * landscape, by day and by night.
 */
abstract class PageFragment extends Fragment {

    //three pages on one screen
    static boolean isTabletMode() {
        return MainActivity.TABLET ^ MainActivity.reverseModeMain;
    }

    static View inflate(LayoutInflater inflater, int portrait, int landscape, int portraitNight, int landscapeNight) {
        //with three pages on one screen each one has the other orientation
        boolean wide = MainActivity.landscape ^ isTabletMode();
        int layout;
        if (MainActivity.noite) layout = wide ? landscapeNight : portraitNight;
        else layout = wide ? landscape : portrait;
        return inflater.inflate(layout, null);
    }

    <T extends View> T view(int id) {
        return getView().findViewById(id);
    }

    void setText(int id, String text) {
        TextView view = view(id);
        view.setText(text);
    }

    //for texts in a small space: they do not grow with the size of the fonts in the settings of the device
    //Only once for each view
    static void limitTextSize(TextView view) {
        float fontScale = view.getResources().getConfiguration().fontScale;
        if (fontScale > 1f) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, view.getTextSize() / fontScale);
    }

    //the view keeps its space when it is hidden
    void setVisible(int id, boolean visible) {
        view(id).setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
    }

    static int textColor() {
        return MainActivity.noite ? Color.WHITE : Color.BLACK;
    }

    //red for an alarm, orange for a warning
    void setLevel(int id, boolean warning, boolean alarm) {
        int color = textColor();
        if (warning) color = getResources().getColor(R.color.laranja);
        if (alarm) color = Color.RED;
        TextView view = view(id);
        view.setTextColor(color);
    }

    void showTemperature(int id, double temperature, int decimals, double warm, double hot) {
        setText(id, KangooValues.text(temperature, decimals, " \u00b0C"));
        setLevel(id, temperature >= warm, temperature >= hot);
    }
}
