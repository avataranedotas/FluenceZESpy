package pt.alexmol.fluencezespy;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

/** The last lines of the settings: the version of the app and the search for a newer one, see UpdateCheck. */
final class UpdateSettings {

    private static final String STATE_CHECKED = "updateChecked";
    private static final int BACKGROUND = 0xFFF0ECD0;
    private static final int BACKGROUND_NEW = 0xFFCFE8D5;

    private final Activity activity;
    private final TextView version;
    private final TextView link;
    private final View row;
    private final CheckBox atStart;
    private final CheckBox preReleases;
    private final Button checkNow;
    private final Runnable listener = this::show;
    //with the button, then the result is also shown if the check at the start is off
    private boolean checked;

    UpdateSettings(Activity activity, Bundle state) {
        this.activity = activity;
        version = activity.findViewById(R.id.version);
        link = activity.findViewById(R.id.projectLink);
        //a text with a placeholder loses the underline of the resource
        link.setPaintFlags(link.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        row = activity.findViewById(R.id.projectPage);
        atStart = activity.findViewById(R.id.checkBoxUpdate);
        preReleases = activity.findViewById(R.id.checkBoxPreReleases);
        checkNow = activity.findViewById(R.id.buttonUpdate);

        checked = state != null && state.getBoolean(STATE_CHECKED);
        atStart.setChecked(UpdateCheck.isEnabled(activity));
        preReleases.setChecked(UpdateCheck.isWithPreReleases(activity));
        atStart.setOnCheckedChangeListener((view, on) -> show());
        preReleases.setOnCheckedChangeListener((view, on) -> show());
        checkNow.setOnClickListener(view -> {
            checked = true;
            UpdateCheck.check(activity);
            show();
        });
    }

    void onResume() {
        UpdateCheck.setListener(listener);
        show();
    }

    void onPause() {
        UpdateCheck.removeListener(listener);
    }

    void saveState(Bundle state) {
        state.putBoolean(STATE_CHECKED, checked);
    }

    void save(SharedPreferences.Editor editor) {
        editor.putBoolean(UpdateCheck.SETTING, atStart.isChecked());
        editor.putBoolean(UpdateCheck.SETTING_PRE_RELEASES, preReleases.isChecked());
    }

    //the page that a tap on the line opens
    String page() {
        String project = activity.getString(R.string.project_page_url);
        return newVersion() == null ? project : project + "/releases";
    }

    private AppVersion newVersion() {
        return atStart.isChecked() || checked ? UpdateCheck.available(activity, preReleases.isChecked()) : null;
    }

    private void show() {
        String own = BuildConfig.VERSION_NAME;
        AppVersion newer = UpdateCheck.isRunning() ? null : newVersion();
        if (newer != null) {
            version.setText(activity.getString(R.string.update_available, newer.name));
            link.setText(activity.getString(R.string.update_open, own));
        }
        else {
            version.setText(activity.getString(R.string.app_version, own, status()));
            link.setText(R.string.project_page);
        }
        version.setTypeface(null, newer != null ? Typeface.BOLD : Typeface.NORMAL);
        row.setBackgroundColor(newer != null ? BACKGROUND_NEW : BACKGROUND);
        checkNow.setEnabled(!UpdateCheck.isRunning());
        checkNow.setText(UpdateCheck.isRunning() ? R.string.update_running_short : R.string.update_check_now);
    }

    private String status() {
        if (UpdateCheck.isRunning()) return activity.getString(R.string.update_running);
        if (!atStart.isChecked() && !checked) return "";
        switch (UpdateCheck.result(activity)) {
            case DONE:
                return activity.getString(R.string.update_none);
            case NO_INTERNET:
                return activity.getString(R.string.update_no_internet);
            case NO_ANSWER:
                return activity.getString(R.string.update_no_answer);
            default:
                return "";
        }
    }
}
