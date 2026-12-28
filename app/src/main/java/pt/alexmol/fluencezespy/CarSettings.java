package pt.alexmol.fluencezespy;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * The part of the settings for the car on the page "General": vehicle, colour and tint of the rear windows.
 */
final class CarSettings {

    private final AppCompatActivity activity;
    private final CarPicture car;
    private final String[] colourNames;

    CarSettings(AppCompatActivity activity, CarPicture car) {
        this.activity = activity;
        this.car = car;
        colourNames = activity.getResources().getStringArray(R.array.car_body_names);

        String[] tintNames = new String[CarPicture.TINTS];
        for (int i = 0; i < tintNames.length; i++) tintNames[i] = tintName(i);

        ColourPalette colours = activity.findViewById(R.id.carcolours);
        colours.setColours(activity.getResources().getIntArray(R.array.car_body_colours), colourNames, position -> {
            car.setColour(position);
            show();
        });
        ColourPalette tints = activity.findViewById(R.id.cartints);
        tints.setColours(activity.getResources().getIntArray(R.array.car_tint_colours), tintNames, position -> {
            car.tint = position;
            show();
        });

        Spinner models = activity.findViewById(R.id.carspinner);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(activity, R.array.car_array,
                android.R.layout.simple_list_item_1);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        models.setAdapter(adapter);
        models.setSelection(car.model);
        models.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (car.model == position) return;
                car.model = position;
                show();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        show();
    }

    private String tintName(int position) {
        return activity.getString(R.string.car_tint_step, position + 1, CarPicture.TINTS);
    }

    private void show() {
        ((ImageView) activity.findViewById(R.id.carpreview)).setImageDrawable(car.car(activity, false));
        ((ColourPalette) activity.findViewById(R.id.carcolours)).select(car.colour());
        ((TextView) activity.findViewById(R.id.carcolourname)).setText(colourNames[car.colour()]);
        ((ColourPalette) activity.findViewById(R.id.cartints)).select(car.tint);
        ((TextView) activity.findViewById(R.id.cartintname)).setText(tintName(car.tint));
        activity.findViewById(R.id.cartintgroup).setVisibility(
                car.model == CarPicture.MAXI ? View.VISIBLE : View.GONE);
    }

    int[] state() {
        return car.state();
    }

    void save(SharedPreferences.Editor editor) {
        car.save(editor);
        MainActivity.car = car;
    }
}
