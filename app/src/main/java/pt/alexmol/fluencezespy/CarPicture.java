package pt.alexmol.fluencezespy;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;

/**
 * The picture of the car in the colours that the user selected. The drawings take their colours from
 * attributes of a theme. Drawings, styles and palettes come from tools/car_pictures.py.
 */
final class CarPicture {

    static final int TRANSPORTER = 0;
    static final int MAXI = 1;

    //positions in the palettes
    static final int COLOURS = 16;
    static final int TINTS = 8;
    private static final int WHITE = 0;
    private static final int LIGHT_BLUE = 11;
    private static final int DARK_TINT = 6;

    int model = MAXI;
    int tint = DARK_TINT;                                   //rear side windows, only the Maxi has them
    private final int[] colours = {WHITE, LIGHT_BLUE};      //each model keeps its own colour

    int colour() {
        return colours[model];
    }

    void setColour(int colour) {
        colours[model] = colour;
    }

    static CarPicture load(SharedPreferences settings) {
        CarPicture car = new CarPicture();
        car.model = settings.getInt("carmodel", MAXI) == TRANSPORTER ? TRANSPORTER : MAXI;
        car.colours[TRANSPORTER] = choice(settings.getInt("carcolourtransporter", WHITE), COLOURS, WHITE);
        car.colours[MAXI] = choice(settings.getInt("carcolourmaxi", LIGHT_BLUE), COLOURS, LIGHT_BLUE);
        car.tint = choice(settings.getInt("cartint", DARK_TINT), TINTS, DARK_TINT);
        return car;
    }

    void save(SharedPreferences.Editor editor) {
        editor.putInt("carmodel", model);
        editor.putInt("carcolourtransporter", colours[TRANSPORTER]);
        editor.putInt("carcolourmaxi", colours[MAXI]);
        editor.putInt("cartint", tint);
    }

    static int choice(int value, int count, int otherwise) {
        return value >= 0 && value < count ? value : otherwise;
    }

    int[] state() {
        return new int[]{model, colours[TRANSPORTER], colours[MAXI], tint};
    }

    static CarPicture fromState(int[] state) {
        CarPicture car = new CarPicture();
        car.model = state[0];
        car.colours[TRANSPORTER] = state[1];
        car.colours[MAXI] = state[2];
        car.tint = state[3];
        return car;
    }

    Drawable car(Context context, boolean night) {
        return painted(context, model == TRANSPORTER ? R.drawable.car_transporter : R.drawable.car_maxi, night);
    }

    //drawn over the car
    Drawable charging(Context context, boolean night) {
        return painted(context, model == TRANSPORTER
                ? R.drawable.car_transporter_charging : R.drawable.car_maxi_charging, night);
    }

    //at night a light outline separates dark colours from the black background
    private Drawable painted(Context context, int drawable, boolean night) {
        Resources resources = context.getResources();
        Resources.Theme theme = resources.newTheme();
        theme.setTo(context.getTheme());
        theme.applyStyle(style(resources, R.array.car_body_styles, colour()), true);
        theme.applyStyle(style(resources, R.array.car_tint_styles, tint), true);
        theme.applyStyle(night ? R.style.CarNight : R.style.CarDay, true);
        return resources.getDrawable(drawable, theme);
    }

    private static int style(Resources resources, int list, int position) {
        TypedArray styles = resources.obtainTypedArray(list);
        int style = styles.getResourceId(position, 0);
        styles.recycle();
        return style;
    }
}
