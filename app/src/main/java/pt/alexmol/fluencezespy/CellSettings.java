package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** The lines of the settings for the warnings of the cells, see CellAlarm. */
final class CellSettings {

    private final Activity activity;
    private final Limit low;
    private final Limit difference;
    private final CheckBox voiceOn;
    private final RadioButton german;
    private final RadioButton english;
    private final CellVoice voice;

    //a check box with a slider
    private final class Limit {
        final CellWarning.Kind kind;
        final CheckBox on;
        final SeekBar slider;
        final TextView value;
        final int lowest;
        final int step;

        Limit(CellWarning.Kind kind, int on, int slider, int value, int lowestLabel, int highestLabel,
              int lowest, int highest, int step) {
            this.kind = kind;
            this.on = activity.findViewById(on);
            this.slider = activity.findViewById(slider);
            this.value = activity.findViewById(value);
            this.lowest = lowest;
            this.step = step;
            ((TextView) activity.findViewById(lowestLabel))
                    .setText(CellWarning.text(kind, lowest, Locale.getDefault()));
            ((TextView) activity.findViewById(highestLabel))
                    .setText(CellWarning.text(kind, highest, Locale.getDefault()));
            this.slider.setMax((highest - lowest) / step);
            this.on.setSaveEnabled(false);
            this.slider.setSaveEnabled(false);
            this.on.setOnCheckedChangeListener((view, checked) -> show());
            this.slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    show();
                }

                @Override
                public void onStartTrackingTouch(SeekBar bar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                }
            });
        }

        void set(boolean checked, int millivolts) {
            on.setChecked(checked);
            slider.setProgress((millivolts - lowest) / step);
            show();
        }

        int millivolts() {
            return lowest + slider.getProgress() * step;
        }

        void show() {
            value.setText(CellWarning.text(kind, millivolts(), Locale.getDefault()));
            slider.setContentDescription(on.getText());
            slider.setEnabled(on.isChecked());
            value.setEnabled(on.isChecked());
            value.setAlpha(on.isChecked() ? 1f : 0.4f);
        }
    }

    CellSettings(Activity activity, Bundle state) {
        this.activity = activity;
        low = new Limit(CellWarning.Kind.LOW_CELL, R.id.checkBoxCellLow, R.id.cellLowLimit, R.id.cellLowValue,
                R.id.cellLowLimitLowest, R.id.cellLowLimitHighest,
                CellWarning.LOWEST_VOLTAGE, CellWarning.HIGHEST_VOLTAGE, CellWarning.VOLTAGE_STEP);
        difference = new Limit(CellWarning.Kind.DIFFERENCE, R.id.checkBoxCellDifference, R.id.cellDifferenceLimit,
                R.id.cellDifferenceValue, R.id.cellDifferenceLimitLowest, R.id.cellDifferenceLimitHighest,
                CellWarning.LOWEST_DIFFERENCE, CellWarning.HIGHEST_DIFFERENCE, CellWarning.DIFFERENCE_STEP);
        voiceOn = activity.findViewById(R.id.checkBoxCellVoice);
        german = activity.findViewById(R.id.cellVoiceGerman);
        english = activity.findViewById(R.id.cellVoiceEnglish);
        voiceOn.setSaveEnabled(false);
        german.setSaveEnabled(false);
        english.setSaveEnabled(false);

        SharedPreferences settings = activity.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0);
        boolean isGerman = CellAlarm.isGerman(settings);
        if (state == null) {
            low.set(settings.getBoolean(CellAlarm.SETTING_LOW_ON, false),
                    settings.getInt(CellAlarm.SETTING_LOW_LIMIT, CellWarning.DEFAULT_VOLTAGE));
            difference.set(settings.getBoolean(CellAlarm.SETTING_DIFFERENCE_ON, false),
                    settings.getInt(CellAlarm.SETTING_DIFFERENCE_LIMIT, CellWarning.DEFAULT_DIFFERENCE));
            voiceOn.setChecked(settings.getBoolean(CellAlarm.SETTING_VOICE, false));
        }
        else {
            low.set(state.getBoolean(CellAlarm.SETTING_LOW_ON), state.getInt(CellAlarm.SETTING_LOW_LIMIT));
            difference.set(state.getBoolean(CellAlarm.SETTING_DIFFERENCE_ON),
                    state.getInt(CellAlarm.SETTING_DIFFERENCE_LIMIT));
            voiceOn.setChecked(state.getBoolean(CellAlarm.SETTING_VOICE));
            isGerman = state.getBoolean(CellAlarm.SETTING_GERMAN);
        }
        german.setChecked(isGerman);
        english.setChecked(!isGerman);
        voiceOn.setOnCheckedChangeListener((view, checked) -> showVoice());
        showVoice();

        voice = new CellVoice(activity);
        voice.setOnMissing(() -> Toast.makeText(activity, R.string.cell_voice_missing, Toast.LENGTH_LONG).show());
        activity.findViewById(R.id.cellVoiceTest).setOnClickListener(view -> voice.speak(
                CellWarning.speech(CellWarning.Kind.LOW_CELL, low.millivolts(), german.isChecked(), true),
                german.isChecked()));
    }

    private void showVoice() {
        german.setEnabled(voiceOn.isChecked());
        english.setEnabled(voiceOn.isChecked());
        activity.findViewById(R.id.cellVoiceTest).setEnabled(voiceOn.isChecked());
    }

    void onStop() {
        voice.release();
    }

    void saveState(Bundle state) {
        state.putBoolean(CellAlarm.SETTING_LOW_ON, low.on.isChecked());
        state.putInt(CellAlarm.SETTING_LOW_LIMIT, low.millivolts());
        state.putBoolean(CellAlarm.SETTING_DIFFERENCE_ON, difference.on.isChecked());
        state.putInt(CellAlarm.SETTING_DIFFERENCE_LIMIT, difference.millivolts());
        state.putBoolean(CellAlarm.SETTING_VOICE, voiceOn.isChecked());
        state.putBoolean(CellAlarm.SETTING_GERMAN, german.isChecked());
    }

    void save(SharedPreferences.Editor editor) {
        editor.putBoolean(CellAlarm.SETTING_LOW_ON, low.on.isChecked());
        editor.putInt(CellAlarm.SETTING_LOW_LIMIT, low.millivolts());
        editor.putBoolean(CellAlarm.SETTING_DIFFERENCE_ON, difference.on.isChecked());
        editor.putInt(CellAlarm.SETTING_DIFFERENCE_LIMIT, difference.millivolts());
        editor.putBoolean(CellAlarm.SETTING_VOICE, voiceOn.isChecked());
        editor.putBoolean(CellAlarm.SETTING_GERMAN, german.isChecked());
    }
}
